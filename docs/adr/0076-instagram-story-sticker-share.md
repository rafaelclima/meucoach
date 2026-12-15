# ADR 0076 — Compartilhar a arte como figurinha no Instagram Stories

**Status:** Aceito e implementado em 01/12/2026 — decisão do usuário 0. Requer um Facebook App ID para habilitar em produção; validação no aparelho pendente.
**Data:** 2026-12-01
**Responsável:** usuário 0 (decisão de produto) e implementação
**Documentos de origem:** [`ADR 0058`](0058-art-png-route.md), [`ADR 0075`](0075-art-no-gps-stacked-and-scrim.md), [`PRD_ARTE_PNG_ROTA.md`](../archive/PRD_ARTE_PNG_ROTA.md), [`PRD_ARTE_FOTO_EDITOR.md`](../archive/PRD_ARTE_FOTO_EDITOR.md)

---

## 1. Contexto

A referência do Strava mostra o card transparente já **usado como figurinha**
sobre uma foto no editor do Instagram, com “Instagram Story” como destino
direto na folha de compartilhamento. Hoje o MeuCoach abre o chooser genérico
do Android (`ACTION_SEND`); o PNG pode acabar como fundo do story, não como
figurinha.

O contrato do Instagram para Android (`com.instagram.share.ADD_TO_STORY`)
aceita um **sticker asset** (`interactive_asset_uri`) e cores de fundo. Desde
janeiro de 2023 ele exige um **Facebook App ID** em `source_application`;
sem esse ID o Instagram mostra “The app you shared from doesn't currently
support sharing to Stories”. O projeto não tem um App ID configurado.

## 2. Decisão

### 2.1 Ação opcional e feature-gated

- O botão “Instagram Story” aparece **somente** quando:
  - o fundo da arte é `TRANSPARENT` (a figurinha é o caso de uso);
  - `INSTAGRAM_APP_ID` está configurado;
  - o pacote `com.instagram.android` está instalado.
- Sem qualquer um desses, o botão fica oculto e o “Compartilhar” genérico
  continua disponível. Não há placeholder de App ID nem erro na tela.
- O App ID vem de `BuildConfig.INSTAGRAM_APP_ID`, preenchido por
  `-PinstagramAppId=...` no Gradle ou por `INSTAGRAM_APP_ID=... ./install.sh`.
  É um identificador público, não um segredo; fica vazio no repositório.

### 2.2 Contrato do intent

- `InstagramStoryShare.createStickerIntent` monta:
  - action `com.instagram.share.ADD_TO_STORY`;
  - package `com.instagram.android`;
  - `source_application` = App ID;
  - `interactive_asset_uri` = PNG transparente via FileProvider;
  - `top_background_color`/`bottom_background_color` = `#08090B` (fundo
    escuro da marca enquanto o usuário não escolhe uma foto);
  - `image/png` + `FLAG_GRANT_READ_URI_PERMISSION`.
- O FileProvider ganha o path `cache/art/`; o exportador devolve um
  `shareUri` (URI de conteúdo do cache) além do URI do MediaStore.
- A tela concede leitura explícita ao pacote do Instagram e abre o intent;
  se o intent não resolver, cai no chooser com o PNG/MediaStore.
- O modo Foto continua usando o “Compartilhar” genérico (o JPG é o card
  completo); a figurinha é específica do transparente.

### 2.3 Fluxo e estados

- O botão dispara o mesmo export síncrono da arte; o `ArtExportUiState`
  carrega `ArtShareTarget.INSTAGRAM` e o `shareUri`. Quando o export termina,
  a tela abre o Instagram uma única vez e consome o evento, como o share
  genérico (P0-2).
- “Tentar novamente” repete o alvo (genérico ou Instagram).
- Se o usuário cancelar no Instagram, o app não recebe callback; nada é
  publicado pelo MeuCoach e nenhum estado é inventado.

### 2.4 Privacidade

- Nada é enviado antes do toque e da escolha no Instagram. O app não recebe
  link, não faz upload próprio e não adiciona analytics.
- O PNG/JPEG já é o artefato que o usuário vê; o FileProvider usa o cache
  privado e concede leitura apenas ao pacote do Instagram.

## 3. Alternativas rejeitadas

| Alternativa | Motivo |
|---|---|
| `ACTION_SEND` com `image/png` como “Instagram Story” | O Instagram tende a abrir como fundo, não como figurinha; não atende à referência. |
| App ID de placeholder | O Instagram rejeita desde 2023; pior que esconder o botão. |
| Adicionar o SDK do Facebook/Instagram | Dependência nova e App ID continuam necessários; o contrato é um intent. |
| “Copiar link” do Strava | O MeuCoach é local-first e não tem URL pública de atividade. |
| Copiar imagem para a área de transferência | O Instagram não aceita colar imagem como figurinha; não resolve. |
| Mostrar o botão sem o Instagram instalado | Dead-end; o chooser genérico já cobre. |
| Compartilhar o JPG da foto como figurinha | A foto é full-bleed; o card já é o fundo. |

## 4. Consequências

### Boas

- O fluxo da referência (PNG transparente → figurinha sobre a foto) fica a
  um toque quando o App ID estiver configurado.
- Nenhuma dependência nova; o contrato é um intent documentado.
- Fallback explícito para o chooser; o CTA nunca trava.
- O share genérico e o Salvar continuam intactos.

### Ruins / riscos

- **Bloqueio de produto:** sem Facebook App ID o botão não existe; é uma
  dependência de conta Meta, não de código.
- **Contrato externo:** o Instagram pode mudar o intent; o fallback e o
  teste no aparelho são obrigatórios.
- **FileProvider:** o path `cache/art/` precisa continuar existindo e o
  arquivo precisa estar vivo no momento do toque; o exportador mantém o
  arquivo recém-publicado.
- **Sem callback:** não há confirmação de publicação; a UI não promete isso.
- **Teste de unidade:** o FileProvider do Robolectric pode ficar instável
  entre classes; a validação final é no aparelho.

## 5. Implementação e aceite

Ordem:

1. `BuildConfig.INSTAGRAM_APP_ID` + `<queries>` do pacote + path do
   FileProvider.
2. `InstagramStoryShare` + testes do intent/configuração.
3. `ArtPngExport.Published.shareUri` + `ArtShareTarget` no VM/estado.
4. UI: botão “Instagram Story”, loading por alvo, fallback no chooser.
5. Docs/DoD.

Aceite:

- `assembleDebug`, `check`, `spotlessCheck`, `koverVerify`, lint/detekt
  verdes.
- Sem App ID/Instagram: botão oculto; “Compartilhar” e “Salvar” inalterados.
- Com App ID e Instagram: intent com action, package, App ID, URI do
  FileProvider, cores e grant; falha cai no chooser.
- O evento de share abre uma vez e é consumido; retry preserva o alvo.
- Nenhum dado real no diff; validação no aparelho com o usuário 0.

## 6. Referências

- [Instagram Platform — Sharing to stories](https://developers.facebook.com/documentation/instagram-platform/sharing-to-stories)
- `app/src/main/kotlin/com/meucoach/app/story/InstagramStoryShare.kt`
- `app/src/main/kotlin/com/meucoach/app/story/ArtPngExporter.kt`
- `app/src/main/kotlin/com/meucoach/app/ui/activitydetail/ActivityDetailViewModel.kt`
- `app/src/main/kotlin/com/meucoach/app/ui/activitydetail/ArtStudioContent.kt`
