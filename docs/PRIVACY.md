# PRIVACIDADE.md — Privacidade e segurança de dados

**Versão:** 1.0 · **Data:** 09/12/2026 · **Escopo:** fonte interna para a política
de privacidade e para o formulário de Data Safety da Play. Não é texto jurídico
publicado; qualquer publicação deve passar por revisão legal.

O MeuCoach é **local-first**: o perfil, os treinos, os check-ins, as métricas, os
planos e o histórico do Coach ficam no aparelho. Não há conta, analytics, ads ou
rastreamento de uso. O backup do Android fica desativado; exportar e apagar são
ações explícitas.

## 1. O que fica no aparelho

- Perfil, disponibilidade, preferências de dias, provas e objetivos.
- Atividades importadas (FIT/TCX/GPX), amostras, voltas e métricas derivadas.
- Check-ins, prontidão, carga e prescrições.
- Histórico do Coach (`chat_turns`), com TTL e apagar por item/histórico.
- Modelo do Coach offline (`.litertlm`), em `filesDir/coach/models/<id>/`, fora
  do backup e apagável por modelo.
- Export JSON e arquivos de story/arte só existem depois de uma ação do usuário.
- O export JSON inclui o estado local não relacional no bloco `localState` (fase Começo, consentimento do Coach, opt-in de clima, tutorial). Ele não contém segredos — o token do proxy é configuração de build, nunca preferência salva — e ainda não reconstrói o app sozinho: restore continua fora do MVP.

## 2. O que pode sair do aparelho

| Destino | Quando | O que vai | O que não vai |
|---|---|---|---|
| Proxy do Coach / upstream | Usuário consentiu (v4) e pediu uma resposta remota | pergunta sanitizada, intent/slots, dossiê do motor com fatos e números já calculados | nome, GPS, arquivo bruto, timestamps UTC exatos, amostras cruas |
| Open-Meteo | Usuário ligou o clima e escolheu a cidade | centroide aproximado da cidade (2 casas decimais) | treino, saúde, nome, GPS exato |
| Hugging Face | Usuário baixou um modelo | requisição do arquivo do modelo | qualquer dado de treino/saúde |
| Health Connect | Leitura local autorizada | nada é enviado pelo app; a leitura fica no aparelho | escrita ou upload |

O Coach local **não envia a resposta** para lugar nenhum. O selo “No aparelho”
aparece só depois que a resposta passou pelo mesmo validador e pela procedência
real (`local`/`proxy`) registrada em `chat_turns`.

**Validado em 10/12/2026:** com Wi-Fi e dados desligados (`ping` sem rota), o
Gemma 4 E2B respondeu a uma pergunta livre no aparelho em 10,1 s, com o selo
“No aparelho · Gemma 4 E2B”; a resposta não passou pela rede.

## 3. Modelo local e escolha do usuário

- O modelo é um download explícito, com licença e SHA-256; nunca vai no APK.
- A tela **Dados e serviços → Coach offline** deixa o usuário escolher:
  - **Gemma 3 1B** (≈584 MB, Termos do Gemma): conversa, explicações e revisões
    no aparelho; não faz análise estruturada de corrida.
  - **Gemma 4 E2B** (≈2,59 GB, Apache-2.0): também analisa corridas e monta o
    “como aplicar” no aparelho; usa mais espaço, bateria e memória.
- Apagar um modelo remove só aquele arquivo; o outro, se instalado, continua.
- “Apagar tudo” remove os dois modelos e o histórico; o Health Connect externo
  não é alterado.

## 4. Data Safety (Play) — pontos a confirmar no formulário

- **Coleta:** dados de saúde/fitness e atividade do app são processados para a
  função do Coach remoto, somente com consentimento; não são usados para ads.
- **Compartilhamento:** o proxy/upstream e o Open-Meteo são provedores de
  serviço; a política publicada deve declarar finalidade, retenção e segurança.
- **Localização:** apenas cidade aproximada para clima, se o usuário ligar.
- **Exclusão:** exportação e exclusão no app; sem conta. O usuário pode apagar
  histórico, modelo e todos os dados.
- **Segurança:** HTTPS no proxy, no clima e no download do modelo; o app não
  envia payload em log.
- **Modelo:** não é dado de saúde; é um arquivo baixável e apagável.

## 5. Regras de engenharia

- Nunca logar prompt, resposta, nome, GPS, timestamp exato ou payload.
- Toda entrada externa é adapter para o modelo canônico.
- Dado ausente é `null`, nunca `0`.
- Export/delete e reset são transacionais e testados; migrações são aditivas.
- O LLM não decide carga, pace ou plano; toda mudança passa pelo motor e por
  confirmação explícita.
