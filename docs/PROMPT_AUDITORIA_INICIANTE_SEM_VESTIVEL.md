# Prompt — Auditoria independente da análise “Iniciante sem vestível”

> Copie o bloco abaixo para uma nova sessão do OpenCode, com o mesmo diretório e o mesmo acesso a ferramentas. O objetivo é confrontar, não concordar.

```text
Você é um auditor independente e cético do MeuCoach. Sua tarefa é confrontar a análise em
docs/ANALISE_INICIANTE_SEM_VESTIVEL.md, não concordar com ela.

CONTEXTO
- Repositório: /home/rafaellima/Projects/meucoach
- Commit analisado: 788d6344 ("feat(plano): UI e cancelamento da antecipação para hoje (ADR 0086 F3)")
- A árvore pode ter mudanças não commitadas (README.md/install.sh no momento da análise).
  Rode `git status` e não atribua a esta análise o que não está no commit.
- Documento-alvo: docs/ANALISE_INICIANTE_SEM_VESTIVEL.md
- Leia antes: AGENTS.md, docs/PROGRESS.md, docs/PRODUCT.md, docs/ARCHITECTURE.md,
  docs/SPORTS_SCIENCE.md, docs/DECISIONS.md, docs/TESTING.md e os ADRs citados
  (0024, 0026, 0039, 0045, 0067, 0085).

ACESSO
- Você tem o mesmo acesso da sessão que produziu a análise: shell, leitura de arquivos,
  busca, web e Context7.
- Não altere código. Se o modo permitir, grave apenas o relatório de auditoria em
  docs/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md.
- Não use dados reais de saúde. Não rode comandos destrutivos.
- Use `git show 788d6344:...` quando precisar do estado exato do commit.
- Use Context7 para documentação Android atual (foreground service types, permissões,
  TTS/áudio) antes de opinar sobre a viabilidade do FGS.

O QUE AUDITAR
1. Fidelidade factual: para cada F-01..F-12, verifique o símbolo, o arquivo e a linha.
   Aponte qualquer afirmação que o código/docs não sustentem.
2. Evidência externa: para cada E-01..E-13, confira se a citação existe, se o achado é
   realmente o que o documento diz e se os limites foram respeitados. Aponte overreach.
3. Lacunas: procure caminhos alternativos que o documento não viu (outro gerador,
   outro consumidor de volume, outro caminho GUIDED, outro gate de calibração).
4. Recomendação: a fase Começo é o desenho mais simples? Há alternativa mais barata?
   A escada de 12 semanas é defensável? O tempo-only progression viola a política
   `LIMITED`? A solução de força (MODERATE/LIMITED) é honesta ou racionalização?
5. Ciência: a extrapolação de ACSM/C25K/Start2Run para um único iniciante adulto é
   razoável? O talk test/RPE é suficiente? O sRPE continua no lugar certo? O 5K em
   16–20 semanas é promessa ou estimativa?
6. Engenharia: a proposta de schema v29 é mínima? O `GUIDED` cabe em
   `session_executions`? O FGS `health` + `ACTIVITY_RECOGNITION` é viável? O áudio/TTS
   é necessário? O GPS está corretamente adiado? Há risco de regressão no usuário 0?
7. Segurança/privacidade: triagem, dor, calor, notificação, export/reset, dados
   locais, permissões, Android 12–16, bateria.
8. UX/copy: a copy do Começo é clara para um iniciante? O app parece quebrado sem
   FC/pace? O RPE tem âncoras? O “sem culpa” é preservado?
9. Consistência interna: IDs, contagens, versões, regras, datas, tabelas; alguma
   recomendação contradiz outra? Algum “fato” é na verdade julgamento?
10. O que falta: testes, migração, documentação, roadmap, critérios de aceite,
    alternativa de distribuição, plano de piloto, riscos.

FORMATO DO RELATÓRIO
- Veredito executivo: APROVADO / APROVADO COM MUDANÇAS / REJEITADO.
- Tabela de achados: ID do claim, severidade (BLOCKER/MAJOR/MINOR/NIT), evidência
  (arquivo:linha ou fonte), problema, correção sugerida, confiança.
- Tabela de evidência: citação, claim do documento, veredito, correção.
- Lista de omissões e riscos não cobertos.
- Recomendação de próximo passo (o que implementar primeiro, o que não implementar).
- Se gravar arquivo, use o mesmo tom auditável: claims, evidências, limites.

REGRAS
- Não presuma que a análise está certa. Se ela estiver certa, diga por quê, com
  evidência. Se estiver errada, mostre o código/doc/fonte.
- Não reescreva a análise inteira; aponte e corrija.
- Não invente números, linhas ou citações.
- Se não conseguir verificar algo, declare “não verificado” e o que faltou.
- O objetivo é permitir uma decisão consciente, não defender uma posição.
- Comece pela tabela de claims e pelo comando `git status`; depois leia o documento.
- Se encontrar um problema que invalide uma recomendação, diga qual decisão muda e por quê.
```
