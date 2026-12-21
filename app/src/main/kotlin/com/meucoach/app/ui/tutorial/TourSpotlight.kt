package com.meucoach.app.ui.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import com.meucoach.app.R
import com.meucoach.core.designsystem.component.TourSpotlightOverlay

/** Guided stops over the real Hoje, in presentation order (S1–S4). */
enum class TourSpotlightStep {
    READINESS,
    WORKOUT,
    PLAN,
    TABS,
    ;

    companion object {
        fun fromIndex(index: Int?): TourSpotlightStep? = entries.getOrNull(index ?: -1)
    }
}

/**
 * Window-coordinate rects of the guided-stop anchors, registered by the Hoje
 * (S1–S3) and by the bottom bar (S4) while they are composed. A missing rect
 * (scrolled away, large font, keyboard) advances the tour by itself.
 */
class TourSpotlightAnchors {
    private var rects by mutableStateOf<Map<TourSpotlightStep, Rect>>(emptyMap())

    fun rectFor(step: TourSpotlightStep): Rect? = rects[step]

    fun set(step: TourSpotlightStep, rect: Rect) {
        rects = rects + (step to rect)
    }

    fun set(step: TourSpotlightStep, coordinates: LayoutCoordinates) {
        val origin = coordinates.positionInWindow()
        set(
            step,
            Rect(
                origin,
                Offset(
                    origin.x + coordinates.size.width,
                    origin.y + coordinates.size.height,
                ),
            ),
        )
    }

    fun clear(step: TourSpotlightStep) {
        if (step in rects) rects = rects - step
    }
}

/**
 * Renders the current guided stop over the Hoje while the tutorial state is
 * RUNNING. Hosted at the app root (not inside the Hoje list) so the S4 stop
 * can ring the real bottom bar. System back dismisses the whole layer.
 */
@Composable
fun TourSpotlightHost(
    uiState: TutorialUiState,
    anchors: TourSpotlightAnchors,
    onAdvance: () -> Unit,
    onSkipAll: () -> Unit,
    onAnchorMissing: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.spotlightState != TourSpotlightState.RUNNING) return
    val stepIndex = uiState.spotlightStep ?: return
    val step = TourSpotlightStep.fromIndex(stepIndex) ?: return
    val anchorRect = anchors.rectFor(step)
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler { onSkipAll() }

    val missing = isAnchorMissing(anchorRect, containerSize)
    LaunchedEffect(stepIndex, missing) {
        if (!missing) return@LaunchedEffect
        // Let the first layout settle, then re-read the freshest rect/size:
        // an anchor merely registering late must not skip the stop.
        withFrameNanos { }
        if (isAnchorMissing(anchors.rectFor(step), containerSize)) {
            onAnchorMissing(stepIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .testTag("tour-spotlight-host"),
    ) {
        if (!missing && anchorRect != null) {
            val start = uiState.isStartToRun
            val titleRes = when (step) {
                TourSpotlightStep.READINESS -> R.string.tour_spotlight_readiness_title
                TourSpotlightStep.WORKOUT -> R.string.tour_spotlight_workout_title
                TourSpotlightStep.PLAN -> R.string.tour_spotlight_plan_title
                TourSpotlightStep.TABS -> R.string.tour_spotlight_tabs_title
            }
            val bodyRes = when (step) {
                TourSpotlightStep.READINESS -> if (start) {
                    R.string.tour_spotlight_readiness_start_body
                } else {
                    R.string.tour_spotlight_readiness_body
                }

                TourSpotlightStep.WORKOUT -> if (start) {
                    R.string.tour_spotlight_workout_start_body
                } else {
                    R.string.tour_spotlight_workout_body
                }

                TourSpotlightStep.PLAN -> R.string.tour_spotlight_plan_body

                TourSpotlightStep.TABS -> R.string.tour_spotlight_tabs_body
            }
            val primaryRes = if (step == TourSpotlightStep.TABS) {
                R.string.tour_spotlight_tabs_cta
            } else {
                R.string.tour_spotlight_understood
            }
            TourSpotlightOverlay(
                anchorRect = anchorRect,
                title = stringResource(titleRes),
                body = stringResource(bodyRes),
                primaryLabel = stringResource(primaryRes),
                onPrimaryClick = onAdvance,
                onSkipAll = onSkipAll,
                skipAllLabel = stringResource(R.string.tour_spotlight_skip_all),
            )
        }
    }
}

private fun isAnchorMissing(rect: Rect?, containerSize: IntSize): Boolean =
    rect == null || containerSize == IntSize.Zero ||
        rect.bottom <= 0f || rect.top >= containerSize.height.toFloat() ||
        rect.right <= 0f || rect.left >= containerSize.width.toFloat()
