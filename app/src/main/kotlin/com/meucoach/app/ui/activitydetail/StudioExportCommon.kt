package com.meucoach.app.ui.activitydetail

import com.meucoach.core.domain.story.ArtRecipe

/**
 * Shared semantics of the art and foto viva exports (ARQ-06): a recipe edit
 * invalidates an idle confirmation/error but never cancels work in flight,
 * a share handoff is consumed once, and an outcome captured for another
 * recipe is stale. The state machines keep their own tokens/thread handoff.
 */
internal fun isArtRecipeStale(captured: ArtRecipe, current: ArtRecipe): Boolean = current != captured

internal fun <T> invalidateExportWhenEdited(current: T, isExporting: (T) -> Boolean, idle: T): T =
    if (isExporting(current)) current else idle

internal fun <T> consumeShareConfirmation(current: T, isShareDone: (T) -> Boolean, idle: T): T =
    if (isShareDone(current)) idle else current
