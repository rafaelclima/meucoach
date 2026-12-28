# ADR 0108 — Export da foto viva em segundo plano (WorkManager/FGS)

**Status:** **Aceito em 28/12/2026 pelo usuário 0** — decisão do arquiteto chefe para fechar
o achado PER-07 (e a corrida ARQ-02) da auditoria
`docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md`.
**Data:** 2026-12-28
**Escopo:** export do vídeo 9:16 da foto viva (`PhotoFilmExportController`,
`PhotoStoryExporter`), WorkManager/foreground service, notificação, estado da UI
e testes. Sem mudança de motor, domínio, schema Room, permissões ou dados de
saúde; export 100% local, sem rede.
**Relacionado:** ADR 0018 (story em segundo plano), ADR 0061/0062 (arte com
foto e foto viva), ADR 0025 (reset/época de dados), ADR 0109 (foto/arte na
lixeira), `docs/PRIVACY.md` 1.9, `docs/ARCHITECTURE.md`.

---

## 1. Contexto (PER-07/ARQ-02)

O export da foto viva (foto + rota animada + HUD + avatar em MP4 9:16) rodava
no `viewModelScope` chamando `PhotoStoryExporter` direto:

- sair do detalhe cancelava o `viewModelScope` e perdia o trabalho;
- sem foreground service, o processo podia morrer em segundo plano e o vídeo
  nunca terminava;
- `cancel()` e um novo export com o mesmo `forShare` podiam deixar o
  `catch (CancellationException)` do job antigo devolver o novo `Exporting`
  para `Idle`;
- progresso era escrito fora da Main a partir de snapshot do Studio,
  sobrescrevendo edição concorrente;
- não havia restauração de estado ao reabrir a tela nem notificação/resultado
  persistente.

O Story já tinha resolvido o mesmo problema (ADR 0018): WorkManager, FGS
`dataSync`, notificação própria, progresso com ETA, cancelamento cooperativo e
estado restaurado por `WorkInfo`. Falta dar à foto viva a mesma paridade.

## 2. Decisão

### 2.1 WorkManager, worker e foreground service

- `PhotoFilmExportWorker` (`@HiltWorker`, `@AssistedInject`, `CoroutineWorker`)
  é o único ponto WorkManager do export; roda como serviço em primeiro plano
  `dataSync` reutilizando o `SystemForegroundService` `dataSync` já declarado no
  Manifest (sem permissão nova; `POST_NOTIFICATIONS` continua opcional).
- `setForeground` é envolvido em `runCatching` como no Story: Android 12+ pode
  recusar o início em segundo plano e o export segue como melhor esforço.
- `PhotoFilmExportCoordinator` é a fronteira (mesmo estilo de
  `StoryExportCoordinator`), implementada por
  `WorkManagerPhotoFilmExportCoordinator`:
  - trabalho único por atividade: `photo-film-export-<activityId>`;
  - `ExistingWorkPolicy.REPLACE` (um export novo não compete com o anterior);
  - tag `PhotoFilmExportWorker.TAG = "meucoach-photo-film"` (usada também pelo
    reset e pelo expurgo);
  - backoff exponencial pequeno (5 s) no request; o worker não usa `retry`
    (ver §2.4).
- O worker não depende de estado da UI. Reconstrói tudo do zero a partir de um
  input pequeno e serializável em `Data`:
  - `activityId`;
  - `storyRecipeJson` (`StoryRecipeCodec.encode` do `StoryRecipe` capturado — o
    plano/timeline é derivado dele pelo `StoryPlanLoader`);
  - `artRecipeJson` (`ArtRecipeCodec.encode` do estilo; o codec de estilo
    propositalmente não guarda foto/fundo);
  - `photoRecordJson` (`ArtPhotoCodec.encode(activityId, ArtPhotoRecord(background, photo))`);
  - `forShare: Boolean`.
- `PhotoFilmExportProcessor` é o núcleo testável sem WorkManager: valida o
  registro de foto (`background == PHOTO`, `photo != null`, `photo.activityId`
  batendo com a atividade; caso contrário falha com
  `StoryMessages.FILM_EXPORT_FAILED`), carrega o plano determinístico via
  `StoryPlanLoader.load(activityId, storyRecipe)` (ausente → falha
  `StoryMessages.MISSING_GPS`), monta o `ArtRecipe` efetivo
  (`ArtRecipeCodec.decode(artRecipeJson).copy(background = record.background,
  photo = record.photo)`) e chama `PhotoStoryExporter.export(...)` com
  `plan.localDate`, progresso + ETA (`StoryEtaEstimator`) e o provider
  `currentRecipe`.
- **Foto atual no check de publicação:** `PhotoStoryExporter.export` recebe
  `currentRecipe: suspend () -> ArtRecipe`; o processor fornece um provider que
  relê `ArtPhotoStore.loadSnapshot(activityId)` no momento do check (antes de
  publicar) e devolve o estilo capturado + registro atual de fundo/foto. Se a
  foto foi trocada/removida enquanto o vídeo renderizava, o exportador descarta
  o arquivo e devolve `Stale`, sem publicar vídeo obsoleto. O reset também limpa
  `files/art_photo/`, então uma geração antiga vira `Stale` nesse check além da
  barreira de época.

### 2.2 Notificação e progresso

- `PhotoFilmNotifier`/`PhotoFilmNotification` têm canal próprio
  `meucoach-photo-film` (importância baixa), IDs próprios (2_004 resultado,
  2_005 progresso) e deep link para o detalhe da atividade, no mesmo contrato
  do Story: sem `POST_NOTIFICATIONS` a notificação é omitida, nunca o vídeo.
- O worker chama `setProgress` no máximo a cada ~600 ms (e sempre no fim) com
  `KEY_PROGRESS`, `KEY_ETA_SEC` e `KEY_FOR_SHARE` (para a UI restaurar o alvo
  após morte do processo); atualiza a notificação do FGS via `setForeground` no
  máximo a cada ~1,5 s, como o Story (notificação pertence ao WorkManager).

### 2.3 Fila, resultado e estado persistente

- `Completed` → notifica conclusão e retorna
  `Result.success(outputData)` com `KEY_VIDEO_URI`, `KEY_SAVED_TO_GALLERY`,
  `KEY_FOR_SHARE`, `KEY_REUSED` e `KEY_COVER_URI`.
- `Stale` (receita/foto mudou durante o render, ou o vídeo foi descartado) →
  `Result.failure()` + `PhotoFilmExportFailureStore.saveStale(activityId)`, sem
  notificação de falha (é cancelamento lógico, não erro de rede).
- `Failed` → `Result.failure()` + `saveFailure(activityId, message)` +
  notificação de falha; sem retry automático (o `PhotoStoryExporter` já devolve
  falha definitiva e o usuário pode tentar de novo).
- `CancellationException` propaga como cancelamento (WorkInfo `CANCELLED`), sem
  falha nem notificação.
- Muda época de dados durante o render (reset) → `Result.success()` silencioso,
  sem notificar/publicar resultado de outra geração (mesmo contrato do Story).
- `PhotoFilmExportFailureStore` é um `SharedPreferences` próprio
  (`meucoach_photo_film_export`) com `saveFailure`, `saveStale`, `messageFor`,
  `isStale`, `clear`, `clearAll`; é limpo no início de cada export, no delete
  (soft) e no reset.

### 2.4 Controller: máquina de estados sobre `WorkInfo`

`PhotoFilmExportController` deixa de rodar render no `viewModelScope` e mantém
a API (`share`, `save`, `retry`, `cancel`, `consumeShare`, `onRecipeChanged`) e
o contrato `PhotoFilmExportUiState` (`Idle`, `Exporting(progress, forShare)`,
`Done(uri, savedToGallery, forShare, reused, coverUri)`, `Stale`, `Error`):

- Ao iniciar, valida atividade/plano/`artPhotoBusy`/receita PHOTO com foto,
  persiste o estilo quando `artSaveAsDefault`, captura um snapshot imutável de
  `storyRecipe`/`artRecipe`/`photoRecord`/`forShare`, limpa o failure store,
  entra em `Exporting(0f, forShare)` e enfileira no coordinator.
- Observa `coordinator.observe(activityId)` (iniciado no attach do
  `StoryStudioController`) e aplica `WorkInfo` na Main via `updateStudio`
  atômico, preservando edição concorrente do Studio:
  - `ENQUEUED`/`RUNNING` → `Exporting(progress, forShare do request ativo)` (se
    restaurado sem request em memória, lê `KEY_FOR_SHARE` do progresso e cai em
    `lastExport`/`false`);
  - `SUCCEEDED` → `Done(...)` com `outputData` se o snapshot capturado ainda
    bate com a receita/foto atuais (`isArtRecipeStale` + `storyRecipe` +
    registro de foto); senão `Stale` + `saveStale`;
  - `FAILED` → `Stale` se o failure store marcou stale; senão
    `Error(message salva ?? StoryMessages.FILM_EXPORT_FAILED)`;
  - `CANCELLED` → `Idle` se estava `Exporting`.
- Token monotônico por export + `WorkInfo.id` fixado à tentativa atual +
  ids terminais já tratados impedem que progresso/resultado/cancelamento de um
  export antigo sobrescreva o novo. `observe` filtra `CANCELLED` predecessores
  (REPLACE) e estados terminais já consumidos; consumir o share (`Done` →
  `Idle`) não reabre a folha.
- Cancelar (`cancel()`) chama `coordinator.cancel(activityId)` e volta a `Idle`,
  bloqueando adoção de emissões tardias.
- Editar a receita em voo (`onRecipeChanged`) cancela o trabalho real
  (`coordinator.cancel(activityId)`), marca `Stale` e bloqueia emissões
  tardias — o vídeo obsoleto não é publicado (P0-3). Fora de voo, editar
  invalida `Done`/`Error` para `Idle` como antes (P1-4). `updateStoryRecipe`
  também notifica o controller porque o `StoryRecipe` entra no snapshot.
- Retry guarda o último alvo (`forShare`) e reenfileira com a receita atual;
  após reabrir o detalhe, o estado restaurado vem do `WorkInfo` persistente
  (em voo, concluído, falho ou stale), como no Story.

## 3. Alternativas rejeitadas

- **Manter no `viewModelScope` com escopo de `Application`:** ainda morre com o
  processo e perde cancelamento real/notificação/restauração.
- **Foreground service manual:** mais código de plataforma, notificação
  persistente obrigatória e permissões extras; WorkManager + FGS `dataSync`
  reutiliza a infraestrutura já aprovada pelo ADR 0018.
- **Serializar bitmap/foto no input:** `Data` tem limite de ~10 KB e não aceita
  `Bitmap`; a foto já está no `ArtPhotoStore` privado e o input só referencia o
  registro por JSON.
- **Confiar só no `currentRecipe` em memória do Studio:** a UI pode estar
  fechada/morta; reler o `ArtPhotoStore` no publish é a fonte durável.
- **Retry automático em toda falha:** o exportador devolve falha definitiva;
  repetir automaticamente gastaria bateria/CPU sem novo sinal.

## 4. Consequências

- **Positivas:** export sobrevive a sair da tela/trocar de app/morte do
  processo; cancelamento real; progresso com ETA e notificação; estado
  restaurado ao reabrir; corrida ARQ-02 eliminada (token + Main +
  snapshot); foto alterada em voo não publica vídeo obsoleto; sem permissão ou
  dependência nova; export continua 100% local.
- **Custos/limites:** um worker e um canal de notificação a mais; Android 12+
  pode recusar FGS em segundo plano (best effort) e o sistema pode interromper
  trabalhos muito longos (~10 min) — o clipe curta 7–17 s fica bem abaixo, mas
  vale medir em aparelho lento; uma exportação por atividade por vez (REPLACE);
  notificação depende de `POST_NOTIFICATIONS`; restauração de `Exporting`
  depois de morte do processo usa `KEY_FOR_SHARE` do progresso ou o último alvo
  conhecido (fallback `false` se ausente).
- Sem mudança de schema Room, domínio ou motor.

## 5. Testes

- `PhotoFilmExportCoordinatorTest`: nome único, input puro/round-trip (receitas
  e registro de foto), tag, REPLACE e cancelamento.
- `PhotoFilmExportProcessorTest` (Robolectric): receita efetiva/plano
  determinístico, GPS ausente, registro sem foto/atividade estrangeira,
  published/stale/failure, progresso/ETA, provider de foto atual e cancelamento.
- `PhotoFilmExportWorkerTest`: input inválido, sucesso/outputData, falha +
  failure store + notificação, stale sem notificação, cancelamento sem
  falha/notificação, época resetada silenciosa e foreground `dataSync`.
- `PhotoFilmExportFailureStoreTest` e `PhotoFilmNotificationTest`.
- `PhotoFilmExportControllerTest`: snapshot do enqueue, cancelar+novo mantém o
  novo, cancelar ignora progresso/resultado tardio, progresso na Main preserva
  edição concorrente, retry share/save, edição em voo cancela + Stale,
  restauração de WorkInfo (em voo/concluído/stale/erro), consumo único do share
  e erro de enqueue.
- `ActivityDetailViewModelArtPhotoTest`/`ActivityDetailViewModelTest` atualizados
  para o coordinator fake; `ArtStudioContentTest`/`StoryStudioContentTest`
  seguem com o mesmo estado de UI.
- `DataResetCoordinatorTest`: reset cancela trabalho da foto viva por tag, limpa
  o failure store e remove o canal/notificação.

## 6. Referências

- `docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` (PER-07, ARQ-02)
- `docs/adr/0018-story-export-background.md`
- `docs/adr/0061-art-photo-studio.md`, `docs/adr/0062-*` (foto viva)
- `app/src/main/kotlin/com/meucoach/app/story/PhotoFilmExport*.kt`,
  `PhotoFilmNotifier.kt`, `PhotoStoryExporter.kt`
- `app/src/main/kotlin/com/meucoach/app/ui/activitydetail/PhotoFilmExportController.kt`
