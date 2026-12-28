# ADR 0109 — Foto/arte permanece na lixeira até o expurgo definitivo

**Status:** **Aceito em 28/12/2026 pelo usuário 0** — decisão do arquiteto chefe para fechar
o achado PRV-03 da auditoria `docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md`.
**Data:** 2026-12-28
**Escopo:** ciclo de vida da foto/arte per-activity na lixeira de 7 dias,
expurgo automático/manual, reset, copy do diálogo de apagar e testes.
**Emenda explícita:** `docs/adr/0061-art-photo-studio.md` §2.2/§2.6 (ver
addendum §8); alinhado ao `docs/adr/0025-deletion-retention-reset.md`.
**Relacionado:** ADR 0061, ADR 0108, `docs/PRIVACY.md` 1.9,
`docs/DATA_MODEL.md`.

---

## 1. Contexto (PRV-03)

A lixeira de 7 dias do ADR 0025 torna a exclusão de uma atividade restaurável,
mas a implementação anterior removia metadata/foto da arte
(`ArtPhotoStore.remove`) já no soft-delete. O diálogo dizia “não pode ser
desfeita” e “a foto e a arte são removidas agora”, ou seja: (a) contrariava a
lixeira real e (b) apagava definitivamente a foto/arte de forma surpreendente,
sem possibilidade de restauração. Restaurar a corrida não devolvia a foto.

O ADR 0061 original previa `deleteActivity` apagando metadata + arquivo; a
decisão de produto agora explicita que o ciclo de vida da foto/arte acompanha o
da atividade **até o expurgo definitivo**.

## 2. Decisão

### 2.1 Soft-delete (7 dias)

- Excluir uma atividade (soft-delete) **não remove** a foto/arte: metadata
  (`<sha256(activityId)>.json`) e `.jpg` em `files/art_photo/` permanecem.
- `StoryStudioController.cleanupAfterDelete()` continua cancelando os trabalhos
  de story e foto viva (`StoryExportCoordinator.cancel` e
  `PhotoFilmExportCoordinator.cancel` via controller), limpando os failure
  stores (`StoryExportFailureStore` e `PhotoFilmExportFailureStore`) e
  invalidando os exporters em memória (`ArtPngExporter`, `PhotoStoryExporter`)
  para que um vídeo/imagem de antes da lixeira não seja reutilizado.
- Ao restaurar em Perfil › Dados e serviços › Lixeira, a atividade volta com o
  mesmo `activityId` e a foto/arte volta automaticamente, com receita/estado
  carregados normalmente (sem novo import/crop).
- `ArtPhotoStore.sweepOrphans` não pode apagar a foto de uma atividade na
  lixeira: o metadata válido continua referenciando o `photoId`, então o
  arquivo é tratado como referenciado (mesmo > 24 h). Regressão testada.

### 2.2 Expurgo definitivo (automático ou manual) e reset

- `DataManagementViewModel.deletePermanently` (apagar definitivamente na
  lixeira) chama o cleanup de expurgo após o `ActivityRepository.purgeActivity`
  ter sucesso, removendo metadata + arquivo via `ArtPhotoStore.remove(id)`.
- `TrashPurgeWorker` (expurgo automático diário de 7 dias) usa
  `TrashPurgeCleanup` para cada `PurgedActivity`: além do `rawFilePath` já
  removido do staging, remove a foto/arte (`ArtPhotoStore.remove`), limpa os
  failure stores da atividade e cancela best effort os unique works de foto
  viva/story (`PhotoFilmExportCoordinator.uniqueName`, `StoryExportCoordinator.uniqueName`).
- `TrashPurgeCleanup` é best effort por item: falha de arquivo/cancelamento é
  logada (só classe do erro) e não falha o expurgo que já removeu a linha do
  Room; `CancellationException` é relançada.
- Reset (“Apagar tudo”) continua limpando `files/art_photo/`, `meucoach_art`,
  `cache/art`, `cache/films` e as preferências de export; passa também a
  cancelar o trabalho da foto viva por tag (`meucoach-photo-film`), limpar
  `PhotoFilmExportFailureStore` e cancelar notificação/canal
  (`PhotoFilmNotifier.cancelAll`).
- Export JSON não inclui foto/arte (arquivo local privado); nada disso sai do
  aparelho, exceto o vídeo/imagem quando o próprio usuário compartilha.

### 2.3 Copy do diálogo “Apagar corrida?”

- O diálogo passa a dizer a verdade: a corrida vai para a lixeira por 7 dias
  (sai do histórico/tendências/carga; restaurável em Perfil › Dados e serviços ›
  Lixeira) e a foto/arte fica guardada enquanto a corrida estiver na lixeira,
  sendo apagada de vez só no expurgo automático, ao apagar definitivamente ou
  em “Apagar tudo”.
- Testes de copy em `ActivityDetailScreenTest` cobrem a nova frase.

## 3. Alternativas rejeitadas

- **Manter a remoção da foto no soft-delete (contrato antigo do ADR 0061):**
  contradiz a promessa da lixeira, surpreende o usuário e é irreversível no
  gesto que promete restauração por 7 dias.
- **Apagar a foto no restore?** Não há motivo: restaurar devolve a atividade e a
  foto deve voltar com ela; apagar só no expurgo é o ponto do ADR.
- **Guardar foto/arte órfã para sempre:** vaza retenção; o expurgo automático
  de 7 dias e o manual/reset removem.
- **Depender só do `sweepOrphans` para limpar no expurgo:** ele só varre >24 h e
  não é imediato/garantido após o purge; a remoção explícita no expurgo é
  determinística (e o sweep protege metadata válido).

## 4. Consequências

- **Positivas:** lixeira e restauração consistentes para corrida + arte;
  privacidade preservada (retenção máxima de 7 dias na lixeira, remoção
  definitiva no expurgo/reset); copy honesta; nenhum schema/migração novo.
- **Custos/limites:** foto/arte permanecem no aparelho por até 7 dias enquanto
  a corrida estiver na lixeira; o expurgo automático depende do
  `TrashPurgeWorker` diário (e do cleanup explícito no manual/reset); falha de
  arquivo no expurgo é logada e o `sweepOrphans`/reset recuperam o resíduo.
- **Privacidade:** `PRIVACY.md` 1.9 documenta que a foto/arte fica na lixeira
  por até 7 dias e é apagada no expurgo definitivo/reset; export JSON não leva
  foto/arte; o arquivo não sai do aparelho.

## 5. Testes

- `StoryStudioController`/`ActivityDetailViewModelArtPhotoTest`: apagar corrida
  NÃO remove `ArtPhotoStore` (`loadSnapshot` ainda devolve foto/registro);
  restaurar (`restoreActivity`) traz foto + arte; delete cancela work de foto
  viva/story e limpa failure stores; delete invalida exporters.
- `DataManagementViewModelTest`: apagar definitivamente remove metadata +
  arquivo da foto e limpa failure store; restaurar mantém a foto.
- `TrashPurgeWorkerTest`: expurgo de 7 dias remove foto/arte, limpa failure
  stores e cancela unique works; lixeira recente mantém atividade + foto.
- `ArtPhotoStoreTest`: metadata mantido na lixeira continua protegendo o `.jpg`
  no `sweepOrphans` após > 24 h.
- `DataResetCoordinatorTest`: reset continua limpando `art_photos` e agora
  cancela tag/limpa store/remove canal da foto viva.
- `ActivityDetailScreenTest`: copy do diálogo.

## 6. Referências

- `docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` (PRV-03)
- `docs/adr/0025-deletion-retention-reset.md`
- `docs/adr/0061-art-photo-studio.md` (§8 addendum 28/12/2026)
- `docs/adr/0108-export-foto-viva-em-segundo-plano.md`
- `app/src/main/kotlin/com/meucoach/app/data/TrashPurgeWorker.kt`,
  `TrashPurgeCleanup.kt`, `DataResetCoordinator.kt`
- `app/src/main/kotlin/com/meucoach/app/story/ArtPhotoStore.kt`,
  `app/src/main/kotlin/com/meucoach/app/ui/activitydetail/StoryStudioController.kt`
