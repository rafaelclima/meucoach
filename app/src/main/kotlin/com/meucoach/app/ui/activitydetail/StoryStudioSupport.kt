package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import com.meucoach.app.story.ArtLayoutEngine
import com.meucoach.app.story.ArtLayoutTextFactory
import com.meucoach.app.story.ArtPhotoImportError
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.StoryBranding
import com.meucoach.app.story.typeface
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtOffset
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.model.Sex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val ART_PHOTO_LOG_TAG = "ActivityDetailVM"

/** Shared read-only idle state for previews/tests that never start a foto viva export. */
internal val IdlePhotoFilmState: StateFlow<PhotoFilmExportUiState> =
    MutableStateFlow(PhotoFilmExportUiState.Idle).asStateFlow()

internal object StoryStudioLimits {
    /** Accessible nudge step: 2% of the canvas per tap (PRD §5.3). */
    const val NUDGE_STEP = 0.02f

    /** Crop focus step for the accessible arrows: 2% of the source. */
    const val CROP_FOCUS_STEP = 0.02f

    /** Crop zoom step for the accessible −/+ controls. */
    const val CROP_ZOOM_STEP = 0.1f

    /** Crop side below this allows upscale with a strong warning. */
    const val MIN_CROP_SIDE = 540

    /** Crop side below this shows the soft low-resolution warning. */
    const val LOW_RES_SIDE = 1080

    const val PHOTO_LOW_SOFT = "Foto em baixa — o JPG pode ficar suave"
    const val PHOTO_LOW_STRONG = "Foto em baixa resolução — o JPG pode ficar bem suave"
    const val PHOTO_MISSING_WARNING = "A foto anterior não foi encontrada; a arte voltou ao fundo transparente."
}

/** Studio-owned part of the screen state; the view model mirrors it for `ActivityDetailUiState`. */
internal data class StoryStudioState(
    val storyStudio: StoryStudioUiState = StoryStudioUiState(),
    val storyExport: StoryExportUiState = StoryExportUiState.Idle,
    val storyIntroSeen: Boolean = true,
    val avatar: Bitmap? = null,
    val sex: Sex? = null,
)

/** Plans and extra options derived for the activity and current story recipe. */
internal data class StoryStudioPlan(
    val storyPlan: StoryPlan?,
    val artPlan: StoryPlan?,
    val extras: List<StoryExtraOption>,
)

/** Art recipe, photo metadata and quality warnings loaded for one activity. */
internal data class ArtStudioLoad(
    val artRecipe: ArtRecipe,
    val missingPhotoWarning: Boolean,
    val sourceWidth: Int?,
    val sourceHeight: Int?,
    val qualityWarning: String?,
    val cropDraft: ArtPhotoCrop,
)

internal data class StoryStudioInitial(
    val activity: StoredActivity?,
    val lthr: Int?,
    val distanceKm: Double?,
    val recipe: StoryRecipe,
    val plan: StoryStudioPlan,
    val art: ArtStudioLoad,
)

internal data class PendingProfileVisuals(
    val avatarChanged: Boolean,
    val avatar: Bitmap?,
    val sex: Sex?,
    val avatarPath: String?,
)

internal fun artPhotoErrorMessage(error: ArtPhotoImportError): String = when (error) {
    ArtPhotoImportError.SOURCE_UNREADABLE -> "Não foi possível ler a foto. Tente outra imagem."
    ArtPhotoImportError.INVALID_IMAGE -> "Essa imagem não pôde ser usada. Escolha outra foto."
    ArtPhotoImportError.STORAGE -> "Não foi possível salvar a foto. Verifique o espaço e tente de novo."
}

internal fun artEffectiveRecipe(style: ArtRecipe, record: ArtPhotoRecord): ArtRecipe =
    style.copy(background = record.background, photo = record.photo)

internal fun artPhotoSourceSize(store: ArtPhotoStore, photoId: String): Pair<Int, Int>? = runCatching {
    val file = store.photoFile(photoId)
    if (!file.isFile) return null
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    options.outWidth to options.outHeight
}.getOrNull()

internal fun artQualityWarningFor(
    sourceWidth: Int?,
    sourceHeight: Int?,
    format: ArtFormat,
    crop: ArtPhotoCrop?,
): String? {
    val width = sourceWidth ?: return null
    val height = sourceHeight ?: return null
    val validCrop = crop ?: return null
    if (width <= 0 || height <= 0) return null
    val rect = validCrop.resolve(format, width, height) ?: return null
    val cropWidth = ((rect.right - rect.left) * width).toInt()
    val cropHeight = ((rect.bottom - rect.top) * height).toInt()
    val side = minOf(cropWidth, cropHeight)
    return when {
        side < StoryStudioLimits.MIN_CROP_SIDE -> StoryStudioLimits.PHOTO_LOW_STRONG
        side < StoryStudioLimits.LOW_RES_SIDE -> StoryStudioLimits.PHOTO_LOW_SOFT
        else -> null
    }
}

internal fun artMaxZoomFor(sourceWidth: Int?, sourceHeight: Int?, format: ArtFormat): Float {
    val width = sourceWidth ?: return ArtPhotoCrop.MAX_ZOOM
    val height = sourceHeight ?: return ArtPhotoCrop.MAX_ZOOM
    if (width <= 0 || height <= 0) {
        return ArtPhotoCrop.MAX_ZOOM
    }
    val base = ArtPhotoCrop().resolve(format, width, height) ?: return ArtPhotoCrop.MAX_ZOOM
    val baseWidth = ((base.right - base.left) * width)
    val baseHeight = ((base.bottom - base.top) * height)
    val baseSide = minOf(baseWidth, baseHeight)
    if (baseSide < StoryStudioLimits.MIN_CROP_SIDE) return ArtPhotoCrop.MAX_ZOOM
    return (baseSide / StoryStudioLimits.MIN_CROP_SIDE).coerceIn(ArtPhotoCrop.MIN_ZOOM, ArtPhotoCrop.MAX_ZOOM)
}

/**
 * Measures the current card and clamps [desired] to the box-aware safe
 * area, so the stored offset is already effective. Falls back to [desired]
 * when the plan, the text rows or the typeface are unavailable (preview and
 * export still clamp, but the Studio never crashes without a route).
 */
internal fun effectiveArtOffsetFor(
    appContext: Context,
    studio: StoryStudioUiState,
    block: ArtBlock,
    desired: ArtOffset,
): ArtOffset? {
    val plan = studio.artPlan ?: return null
    val recipe = studio.artRecipe
    val text = ArtLayoutTextFactory.fromPlan(plan, plan.localDate, recipe) ?: return null
    val typeface = runCatching { recipe.font.typeface(appContext) }.getOrElse { Typeface.DEFAULT }
    val logoAspect = runCatching {
        StoryBranding.logo(appContext)?.let { logo ->
            if (logo.width > 0 && logo.height > 0) logo.width.toFloat() / logo.height else null
        }
    }.getOrNull()
    return runCatching {
        ArtLayoutEngine(typeface).effectiveOffset(
            format = recipe.format,
            background = recipe.background,
            layout = recipe.layout,
            block = block,
            desired = desired,
            text = text,
            canvasHeight = recipe.format.height.toFloat(),
            logoAspectRatio = logoAspect,
            scrim = recipe.scrim,
        )
    }.getOrNull()
}

internal fun storyDistanceKm(activity: StoredActivity?): Double? = activity?.imported?.distanceM?.let { it / 1_000.0 }
