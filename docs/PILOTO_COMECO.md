# PILOTO — Começo (4 semanas, ADR 0087 Fase A)

**Status:** protocolo assinado em 14/12/2026 pelo usuário 0. Nenhum APK deve ser instalado no aparelho do participante antes deste documento e do aceite do ADR 0087.
**Escopo:** Fase A manual (sem `GUIDED`, sem `runningSec`, sem Health Connect de `ExerciseSession`, sem GPS/BLE).

## 1. Objetivo

Validar se um iniciante adulto sem vestível entende e consegue seguir a fase Começo por 4 semanas, com registro manual e sem promessa de pace, FC ou prazo de 5K. Objetivo do participante: **correr 25 min contínuos conversando**, não um tempo de prova.

## 2. Canal de distribuição

- **APK no Google Drive**, gerado a partir de `./gradlew :app:assembleDebug` (ou build assinado com a chave do projeto).
- **Mesmo keystore em todas as atualizações**, guardado fora do repositório. O `install.sh --export-key/--import-key` ajuda a manter o mesmo debug keystore entre as máquinas; nunca commitar a chave.
- Atualização por cima do app instalado (`adb install -r` ou o instalador do Android) preserva os dados. Assinatura diferente força desinstalar e perde os dados: conferir com `./install.sh --keystore-info` antes de publicar.
- Instalar **sem token de IA** (Enter vazio no `install.sh`); o determinístico funciona.
- Android 12+; confirmar modelo/versão. O Drive exige permitir “instalar apps desconhecidos” para o app usado no download; orientar o participante.
- Sem conta, sem analytics, sem crash reporting. Dados ficam no aparelho; não pedir arquivos de saúde nem prints com dados reais.

## 3. Semana 0 — entrada

1. Onboarding: nome, nascimento, disponibilidade **3 dias com 30 min** (se possível, um dia com 35 min para a semana 12), objetivo “consistência/25 min”.
2. Pergunta funcional: “Você consegue correr 20 minutos seguidos, mesmo devagar, mantendo uma conversa?”. Responder **não** ou **com pausas** e ativar o opt-in “Começar pelo Começo”.
3. Triagem PAR-Q+ adaptada (4 perguntas). Se qualquer resposta for “sim”, o app mostra o aviso e recomenda procurar um profissional de saúde; **não bloqueia**. O participante decide com a informação. Se ele optar por começar, registrar no feedback sem julgar.
4. Explicar: 3 sessões/semana, caminhada-corrida, esforço conversável, sem treino forte/longão; o app não vai inventar pace/FC. A calibração de 30 min só vem depois da formatura.
5. Não instalar Health Connect nem IA para este piloto.

## 4. Semanas 1–4

- 3 sessões/semana, com check-in antes quando possível. O app mostra o dia e o briefing; o participante usa o timer do celular e conclui com “fiz sem registro” (duração + RPE).
- Se a semana tiver <2/3 das sessões concluídas, o app repete a mesma semana; explicar que repetir não é falha.
- Registrar no diário do piloto, uma vez por semana, as 5 perguntas:
  1. Quantas sessões você fez? Conseguiu seguir os intervalos?
  2. O esforço estava conversável? O que te fez correr mais forte?
  3. Sentiu alguma dor? Onde e quando?
  4. O app deixou claro o que fazer hoje? O que confundiu?
  5. Você quer continuar na próxima semana? Por quê?
- Observar também: usou timer ou se perdeu; achou o app “quebrado” por não ter FC/pace; entendeu “conversa completa”; registrou em outro app de celular e tentou trazer o arquivo; o tempo importado bateu com o tempo corrido (pausas inflaram a duração?).

## 5. Critérios de parada (O-11)

Parar o piloto e encaminhar para avaliação se ocorrer **qualquer** um:

- lesão definida como dor que **impede treinar por ≥7 dias** ou que exige avaliação profissional;
- dor no peito, tontura/desmaio ou falta de ar anormal;
- **zero sessões na semana 2** (abandono precoce).

O app não diagnostica. Em qualquer sinal, a conduta é parar/reduzir e procurar avaliação; não “correr por cima”.

## 6. Critérios de sucesso

- ≥ **8/12 sessões** concluídas;
- **sem lesão que interrompa** o piloto;
- o participante explica o plano com as próprias palavras;
- quer continuar na próxima semana.

Não medir peso, pace ou distância como critério. A formatura pode ocorrer com 25 min contínuos conversáveis (registro manual/atualização no Perfil > Começo) ou ao completar 12 semanas; a decisão de Fase B só vem depois deste aprendizado.

## 7. Privacidade e dados

- Nenhum dado real de saúde no repositório, em issues, prints ou prompts.
- Feedback e prints sanitizados (sem nome, GPS, arquivo bruto ou horários UTC exatos).
- “Apagar tudo” no app limpa o estado do Começo; Health Connect externo não é tocado.

## 8. Encerramento

Ao fim das 4 semanas, registrar em `docs/PROGRESS.md`: adesão, lesões, compreensão, intenção de continuar e respostas às 5 perguntas (sem dados identificáveis). Só então avaliar a Fase B (`GUIDED`/`runningSec`/Room v30 — o v29 foi consumido pela limpeza de sono legado da T-28) com nova decisão explícita.
