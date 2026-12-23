# PRIVACIDADE.md — Privacidade e segurança de dados

**Versão:** 1.2 · **Data:** 23/12/2026 · CL-08 local: sem portão de consentimento v4 exportado e default E2B; a linha do proxy segue como legado em retirada até o soak (D-05) · **Escopo:** fonte interna para a política
de privacidade e para o formulário de Data Safety da Play. Não é texto jurídico
publicado; qualquer publicação deve passar por revisão legal.

> **ADR 0097 (aceito em 23/12/2026; implementação pendente):** o novo Coach Livre é
> local-only, sem proxy/token no fluxo, com leitura local por ferramentas read-only e
> retenção D-06. Este documento registra a decisão e distingue o que ainda é o runtime
> legado até as fatias CL-01..CL-07; onde houver conflito, o ADR 0097 prevalece após a
> implementação da fatia correspondente.

O MeuCoach é **local-first**: o perfil, os treinos, os check-ins, as métricas, os
planos e o histórico do Coach ficam no aparelho. Não há conta, analytics, ads ou
rastreamento de uso. O backup do Android fica desativado; exportar e apagar são
ações explícitas.

## 1. O que fica no aparelho

- Perfil, disponibilidade, preferências de dias, provas e objetivos.
- Atividades importadas (FIT/TCX/GPX), amostras, voltas e métricas derivadas.
- Check-ins, prontidão, carga e prescrições.
- Histórico do Coach (`chat_turns`): no legado, TTL 90/180 e apagar por item/histórico.
  No **Coach Livre (ADR 0097, implementação pendente)**, conversa nova fica local até o
  usuário apagar, mediante opt-in explícito na ativação; `traceJson` guarda apenas nome da
  ferramenta + contagem + bucket de período (nunca valores crus/resultados/texto livre).
- Modelo do Coach offline (`.litertlm`), em `filesDir/coach/models/<id>/`, fora
  do backup e apagável por modelo.
- Export JSON e arquivos de story/arte só existem depois de uma ação do usuário.
- O export JSON inclui o estado local não relacional no bloco `localState` (fase Começo, opt-in de clima, tutorial). Desde o CL-08 o consentimento v4 de nuvem não existe mais como preferência exportada: o Coach Livre é local e não tem portão de consentimento (a retenção D-06 é opt-in na ativação). Ele não contém segredos — o token do proxy é configuração de build, nunca preferência salva — e ainda não reconstrói o app sozinho: restore continua fora do MVP.

## 2. O que pode sair do aparelho

| Destino | Quando | O que vai | O que não vai |
|---|---|---|---|
| Proxy do Coach / upstream (legado em retirada — ADR 0097; remoção após soak no CL-08) | Usuário consentiu (v4) e pediu uma resposta remota no caminho legado | pergunta sanitizada, intent/slots, dossiê do motor com fatos e números já calculados | nome, GPS, arquivo bruto, timestamps UTC exatos, amostras cruas |
| Coach Livre (ADR 0097, a implementar) | Sempre no aparelho | nada — nenhuma chamada de rede no fluxo do Coach | todos os dados locais ficam no aparelho |
| Open-Meteo | Usuário ligou o clima e escolheu a cidade | centroide aproximado da cidade (2 casas decimais) | treino, saúde, nome, GPS exato |
| Hugging Face | Usuário baixou um modelo | requisição do arquivo do modelo | qualquer dado de treino/saúde |
| Health Connect | Leitura local autorizada | nada é enviado pelo app; a leitura fica no aparelho | escrita ou upload |

O Coach local **não envia a resposta** para lugar nenhum. O selo “No aparelho”
aparece só depois que a resposta passou pela procedência real (`local`/`proxy`)
registrada em `chat_turns`. No **Coach Livre (ADR 0097, a implementar)** não há
validador semântico de conversa: o selo/“Dados usados” registra as ferramentas
read-only consultadas; números pessoais só podem vir desses resultados (com
reparo/supressão em divergência) e conhecimento geral/contas são livres.

**Validado em 10/12/2026:** com Wi-Fi e dados desligados (`ping` sem rota), o
Gemma 4 E2B respondeu a uma pergunta livre no aparelho em 10,1 s, com o selo
“No aparelho · Gemma 4 E2B”; a resposta não passou pela rede.

## 3. Modelo local e escolha do usuário

- O modelo é um download explícito, com licença e SHA-256; nunca vai no APK.
- A tela **Dados e serviços → Coach offline** deixa o usuário escolher:
  - **Gemma 4 E2B (default desde o CL-08)** (≈2,59 GB, Apache-2.0): conversa
    livre com ferramentas no aparelho; usa mais espaço, bateria e memória.
  - **Gemma 3 1B** (≈584 MB, Termos do Gemma): modo leve explícito; conversa,
    explicações e revisões no aparelho; não faz análise estruturada de corrida.
- **ADR 0097/CL-08:** o modelo default é o **Gemma 4 E2B** (≈2,59 GB, Apache-2.0),
  definido pelo gate do spike CL-01 (dois passes JSON); o Gemma 3 1B (≈584 MB,
  Termos do Gemma) fica como escolha explícita de modo leve. Requisito mínimo de
  aparelho e texto de indisponibilidade são declarados na UX (D-12). Apagar um
  modelo remove só aquele arquivo; “apagar tudo” remove os dois modelos e o
  histórico (incluindo `CHAT`/`traceJson`).
  O Health Connect externo não é alterado pelo “apagar tudo”.

## 4. Data Safety (Play) — pontos a confirmar no formulário

- **Coleta:** no **Coach Livre (ADR 0097, a implementar)**, dados de saúde/fitness e
  atividade são processados **somente no aparelho** para a conversa local; nada é
  coletado/compartilhado com o desenvolvedor ou terceiros para IA. No legado ainda
  ativo durante a migração, o proxy remoto só recebe payload com consentimento v4;
  não é usado para ads.
- **Compartilhamento:** o proxy/upstream legado e o Open-Meteo são provedores de
  serviço; o Coach Livre não compartilha dados de saúde. O download do modelo acessa
  o Hugging Face sem enviar dados de treino/saúde. A política publicada deve declarar
  finalidade, retenção e segurança.
- **Localização:** apenas cidade aproximada para clima, se o usuário ligar; no Coach
  Livre o gateway nunca devolve lat/lon/GPS bruto nem chave de localização do clima.
- **Exclusão:** exportação e exclusão no app; sem conta. O usuário pode apagar
  histórico/conversa, `traceJson`, modelo e todos os dados; legado tem TTL 90/180 e o
  Coach Livre mantém a conversa até apagar com opt-in explícito.
- **Segurança:** HTTPS no clima e no download do modelo; o app não envia payload/
  argumentos/resultados de ferramentas em log.
- **Modelo:** não é dado de saúde; é um arquivo baixável e apagável.

## 5. Regras de engenharia

- Nunca logar prompt, resposta, nome, GPS, timestamp exato, argumentos/resultados de
  ferramentas ou payload.
- Toda entrada externa é adapter para o modelo canônico.
- Dado ausente é `null`, nunca `0`.
- Export/delete e reset são transacionais e testados; migrações são aditivas.
- O LLM não decide carga, pace, plano ou perfil; toda mudança real passa pelo motor e
  por confirmação explícita com diff/undo. O Coach Livre (ADR 0097) é local-only, lê
  dados locais por ferramentas read-only tipadas com paginação/tetos e denylist (sem
  GPS/lat-lon, serial FIT/arquivo bruto, foto/path, peso como base de cálculo, lixeira);
  números pessoais em prosa só vêm desses resultados (reparo/supressão em divergência),
  conhecimento geral/contas são livres, e não há diagnóstico/tratamento/liberação médica.
