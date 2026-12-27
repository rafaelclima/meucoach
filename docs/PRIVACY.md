# PRIVACIDADE.md — Privacidade e segurança de dados

**Versão:** 1.5 · **Data:** 26/12/2026 · Coach Livre local entregue (CL-00..CL-09: sem portão de consentimento v4 exportado, default E2B, conversa local até apagar) e ADR 0099 aceito em 26/12/2026 (modo nuvem DeepSeek: rota `/api/v1/coach/livre/chat`, engine/cliente, preferência “Motor do Coach” e consentimento DP-16 versionado entregues localmente no CP-03/CP-04/CP-05b; default continua **LOCAL** até o flip nomeado pós-CP-08 + aceite; deploy/smoke/eval pendentes; soak D-05/D-13 cessado; `infra/coach-proxy` permanece produção) · **Escopo:** fonte interna para a política
de privacidade e para o formulário de Data Safety da Play. Não é texto jurídico
publicado; qualquer publicação/distribuição deve passar por revisão legal (DP-17/DP-18).

> **ADRs 0097/0099 (0097 aceito em 23/12/2026 e implementado no modo local em CL-00..CL-09; 0099 aceito em 26/12/2026, rota/engine/preferência/consentimento DP-16 entregues localmente no CP-03/CP-04/CP-05b, default LOCAL até o flip nomeado pós-CP-08 + aceite):** o Coach Livre tem dois modos — LOCAL (no aparelho, sem rede, leitura por 15 ferramentas read-only) e NUVEM (DeepSeek via `POST /api/v1/coach/livre/chat` no proxy existente, somente após consentimento explícito DP-16 e o flip nomeado pós-CP-08 + aceite). A retenção no provedor é **desconhecida** (DP-18); a waiver do usuário 0 cobre uso pessoal/single-tenant (DP-17) e não é política geral. Onde houver conflito com texto histórico do legado, prevalecem os ADRs 0097/0099.

O MeuCoach é **local-first**: o perfil, os treinos, os check-ins, as métricas, os
planos e o histórico do Coach ficam no aparelho. Não há conta, analytics, ads ou
rastreamento de uso. O backup do Android fica desativado; exportar e apagar são
ações explícitas. O Coach Livre pode falar com a DeepSeek no modo nuvem opcional
(ADR 0099; default LOCAL até o flip nomeado pós-CP-08 + aceite), sempre por proxy autenticado; o modo LOCAL continua sem
nenhuma chamada de rede.

## 1. O que fica no aparelho

- Perfil, disponibilidade, preferências de dias, provas e objetivos.
- Atividades importadas (FIT/TCX/GPX), amostras, voltas e métricas derivadas.
- Check-ins, prontidão, carga e prescrições.
- Histórico do Coach (`chat_turns`): no legado, TTL 90/180 e apagar por item/histórico.
  No **Coach Livre (ADRs 0097/0099; modo local entregue, rota/engine/preferência/DP-16 entregues localmente, default LOCAL até o flip nomeado pós-CP-08 + aceite)**, conversa nova fica local até o
  usuário apagar, mediante opt-in explícito na ativação; `traceJson` guarda apenas nome da
  ferramenta + contagem + bucket de período (nunca valores crus/resultados/texto livre).
  No modo nuvem, a cópia local (texto final, `traceJson` e proveniência) segue essa mesma
  retenção até o usuário apagar; export/delete/reset removem só a cópia local — eventual
  cópia retida/processada pela DeepSeek está fora do controle do app (DP-18).
- Modelo do Coach offline (`.litertlm`), em `filesDir/coach/models/<id>/`, fora
  do backup e apagável por modelo; é necessário para o modo LOCAL (o modo nuvem não o exige).
- Export JSON e arquivos de story/arte só existem depois de uma ação do usuário.
- O export JSON inclui o estado local não relacional no bloco `localState` (fase Começo, opt-in de clima, tutorial). Desde o CL-08 o consentimento v4 de nuvem não existe mais como preferência exportada: o Coach Livre local não tem portão de consentimento v4 (a retenção D-06 é opt-in na ativação) e o futuro consentimento de nuvem DP-16 será store local versionado, sem schema Room novo. Ele não contém segredos — o token do proxy é configuração de build, nunca preferência salva — e ainda não reconstrói o app sozinho: restore continua fora do MVP.

## 2. O que pode sair do aparelho

| Destino | Quando | O que vai | O que não vai |
|---|---|---|---|
| Proxy do Coach → DeepSeek (modo nuvem do Coach Livre — ADR 0099; rota `/api/v1/coach/livre/chat` entregue localmente no proxy, deploy/smoke pendentes do CP-08) | Usuário ativou/consentiu a nuvem (DP-16, versionado) e a chamada parte do modo nuvem (após o flip nomeado pós-CP-08 + aceite; default LOCAL até lá) | conversa (`YOU`/`COACH`), pergunta atual, snapshot dinâmico **sem nome** (data/fuso/estágio; nome só via `get_profile` quando relevante) e resultados das 15 ferramentas read-only (perfil, treino/plano, saúde/check-in, sono, provas, progresso etc. conforme a pergunta) | GPS/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira, snapshots internos; chave DeepSeek fica só no servidor; retenção no provedor **desconhecida** (DP-18) |
| Coach Livre — modo local (ADR 0097, entregue) | Sempre no aparelho quando escolhido ou em fallback | nada — nenhuma chamada de rede no modo local do Coach | todos os dados locais ficam no aparelho |
| Open-Meteo | Usuário ligou o clima e escolheu a cidade | centroide aproximado da cidade (2 casas decimais) | treino, saúde, nome, GPS exato |
| Hugging Face | Usuário baixou um modelo | requisição do arquivo do modelo | qualquer dado de treino/saúde |
| Health Connect | Leitura local autorizada | nada é enviado pelo app; a leitura fica no aparelho | escrita ou upload |

O Coach local **não envia a resposta** para lugar nenhum. O selo “No aparelho”
aparece só depois que a resposta passou pela procedência real (`local`/`proxy`)
registrada em `chat_turns`; no modo nuvem o selo mostra “Na nuvem · DeepSeek” (ou o
modelo retornado). No **Coach Livre (ADRs 0097/0099)** não há
validador semântico de conversa: o selo/“Dados usados” registra as ferramentas
read-only consultadas; números pessoais só podem vir desses resultados (com
guardião determinístico/reparo de 1 tentativa/supressão por frase com fecho determinístico no caminho pago desde o CP-07; ainda pendente no local)
e conhecimento geral/contas são livres. No modo nuvem, o proxy é stateless (não guarda
conversa/payload) e os logs são apenas estruturais (tokens, cache hit/miss, latência,
status, contagens), nunca payload, pergunta, resposta, argumentos/resultados, reasoning
ou token; `reasoning_content` nunca é exibido/persistido/logado (DP-06).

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
- **Motor do Coach (ADR 0099, entregue no CP-05b):** na tela Dados e serviços → Coach,
  o usuário escolhe entre `Automático (DeepSeek quando disponível)` e `Preferir no
  aparelho`/LOCAL; o default é **LOCAL** até o flip nomeado posterior ao CP-08 + aceite.
  O modo LOCAL não envia nada e o local volta a ser opção/fallback. O modo nuvem exige opt-in
  explícito e versionado na primeira utilização (DP-16; `SharedPreferencesCoachLivreCloudConsentStore`,
  aviso v1), que declara o envio à DeepSeek via proxy, a retenção **desconhecida** no provedor
  (DP-18), a disponibilidade do modo local sem envio e que a conversa local fica até o usuário
  apagar; recusar mantém LOCAL e os cards determinísticos; revogar nas mesmas configurações
  desliga o consentimento, volta a LOCAL e bloqueia novas chamadas à nuvem. A premissa atual é
  uso pessoal/single-tenant (DP-17): qualquer publicação/distribuição reabre esta decisão com
  revisão legal, PRIVACY/Data Safety e autenticação real que não dependa do
  `COACH_PROXY_TOKEN` compartilhado do APK (segredo de portador extraível; rotação em DP-19).

## 4. Data Safety (Play) — pontos a confirmar no formulário

- **Coleta:** no **Coach Livre — modo local (entregue)**, dados de saúde/fitness e
  atividade são processados **somente no aparelho** para a conversa local; nada é
  coletado/compartilhado com o desenvolvedor ou terceiros para IA. No **modo nuvem
  (ADR 0099; rota/engine/preferência/DP-16 entregues localmente, default LOCAL até o flip
  nomeado pós-CP-08 + aceite; deploy/smoke/eval pendentes do CP-08)**, conversa, pergunta,
  snapshot sem nome e resultados das ferramentas read-only saem do aparelho para a DeepSeek
  via proxy existente somente após o opt-in DP-16; a retenção no provedor é
  **desconhecida/não verificável** (DP-18); o consentimento v4 legado não retorna; não é
  usado para ads.
- **Compartilhamento:** no modo local o Coach Livre não compartilha dados de saúde; no
  modo nuvem o provedor é a DeepSeek, atrás do proxy stateless (chave só no servidor),
  com a waiver single-tenant do usuário 0 (DP-17) — não é política geral nem cobre
  distribuição. O Open-Meteo e o Hugging Face são provedores de serviço (clima/modelo)
  sem dados de treino/saúde. A política publicada deve declarar finalidade, retenção
  (incluindo a desconhecida no provedor) e segurança; publicação/distribuição exige
  revisão legal/Data Safety (DP-17/DP-18).
- **Localização:** apenas cidade aproximada para clima, se o usuário ligar; no Coach
  Livre o gateway nunca devolve lat/lon/GPS bruto nem chave de localização do clima.
- **Exclusão:** exportação e exclusão no app; sem conta. O usuário pode apagar
  histórico/conversa, `traceJson`, modelo e todos os dados; legado tem TTL 90/180 e o
  Coach Livre mantém a conversa local até apagar com opt-in explícito. Export/delete/reset
  removem apenas a cópia local; eventual cópia retida/processada pela DeepSeek no modo
  nuvem está fora do controle do app (DP-18).
- **Segurança:** HTTPS no clima, no download do modelo e no proxy do modo nuvem; o app
  não envia payload/argumentos/resultados de ferramentas em log; `DEEPSEEK_API_KEY` nunca
  fica no APK e o `COACH_PROXY_TOKEN` é segredo compartilhado extraível (risco aceito só
  no single-tenant; rotação em DP-19).
- **Modelo:** não é dado de saúde; é um arquivo baixável e apagável.

## 5. Regras de engenharia

- Nunca logar prompt, resposta, nome, GPS, timestamp exato, argumentos/resultados de
  ferramentas, payload, token ou `reasoning_content`.
- Toda entrada externa é adapter para o modelo canônico.
- Dado ausente é `null`, nunca `0`.
- Export/delete e reset são transacionais e testados; migrações são aditivas.
- O LLM não decide carga, pace, plano ou perfil; toda mudança real passa pelo motor e
  por confirmação explícita com diff/undo. O Coach Livre (ADRs 0097/0099) pode rodar no
  aparelho (LOCAL, sem rede) ou na nuvem (DeepSeek via proxy existente, só após DP-16 e
  o flip nomeado pós-CP-08 + aceite); nos dois modos lê dados locais por 15 ferramentas
  read-only tipadas com paginação/tetos e denylist (sem GPS/lat-lon, serial FIT/
  `deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira,
  snapshots internos); números pessoais em prosa só vêm desses resultados
  (reparo/supressão em divergência), conhecimento geral/contas são livres, e não há
  diagnóstico/tratamento/liberação médica nem prescrição personalizada. O modo nuvem
  envia ao provedor apenas o descrito na §2, tem teto de custo por resposta (DP-20) e
  logs estruturais sem payload.
