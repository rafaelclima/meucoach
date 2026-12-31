package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.app.story.InstagramStoryShare
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtOffset
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMetricCatalog
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtStudioContentTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun resetInstagramOverride() {
        InstagramStoryShare.availabilityOverride = null
    }

    @Test
    fun `the chrome segment switches between video and art`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-preview").assertIsDisplayed()
        compose.onNodeWithText("Personalize sua arte").assertIsDisplayed()
        compose.onNodeWithTag("story-generate").assertDoesNotExist()

        compose.onNodeWithTag("story-tab-video").performClick()

        compose.onNodeWithTag("story-generate").assertExists()
    }

    @Test
    fun `the summary line follows the art recipe`() {
        setContent(artRecipe = ArtRecipe(format = ArtFormat.SQUARE, font = ArtFont.ANTON))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithText("1:1 · Anton · texto branco · traçado lima.").assertIsDisplayed()
    }

    @Test
    fun `selects the square format`() {
        var format: ArtFormat? = null
        setContent(onFormat = { format = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-format-square").performScrollTo().performClick()

        assertThat(format).isEqualTo(ArtFormat.SQUARE)
    }

    @Test
    fun `selects the 9x16 story format`() {
        var format: ArtFormat? = null
        setContent(onFormat = { format = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-format-portrait_9_16").performScrollTo().performClick()

        assertThat(format).isEqualTo(ArtFormat.PORTRAIT_9_16)
    }

    @Test
    fun `the summary line follows the 9x16 format`() {
        setContent(artRecipe = ArtRecipe(format = ArtFormat.PORTRAIT_9_16, font = ArtFont.ANTON))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithText("9:16 · Anton · texto branco · traçado lima.").assertIsDisplayed()
    }

    @Test
    fun `toggles art extras up to two`() {
        val toggled = mutableListOf<StoryExtra>()
        setContent(onToggleExtra = { toggled.add(it) })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-extra-date").performScrollTo().performClick()
        compose.onNodeWithTag("art-extra-avg_hr").performScrollTo().performClick()

        assertThat(toggled).containsExactly(StoryExtra.DATE, StoryExtra.AVG_HR)
    }

    @Test
    fun `blocks a third art extra`() {
        setContent(
            artRecipe = ArtRecipe(extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR)),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("EXTRAS (2/2)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-extra-cadence").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `disables an art extra without data and explains why`() {
        setContent(extraOptions = extraOptions(unavailable = setOf(StoryExtra.AVG_HR)))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-extra-avg_hr").performScrollTo()
        compose.onNodeWithTag("art-extra-avg_hr").assertIsNotEnabled()
        compose.onNodeWithText("FC média · sem FC").assertIsDisplayed()
    }

    @Test
    fun `selects text and route colors`() {
        var text: ArtColor? = null
        var route: ArtColor? = null
        setContent(
            onTextColor = { text = it },
            onRouteColor = { route = it },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-text-color-cyan").performScrollTo().performClick()
        compose.onNodeWithTag("art-route-color-coral").performScrollTo().performClick()

        assertThat(text).isEqualTo(ArtColor.CYAN)
        assertThat(route).isEqualTo(ArtColor.CORAL)
    }

    @Test
    fun `selects the route stroke`() {
        var stroke: StoryRouteStroke? = null
        setContent(onRouteStroke = { stroke = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-route-stroke-dashed").performScrollTo().performClick()

        assertThat(stroke).isEqualTo(StoryRouteStroke.DASHED)
    }

    @Test
    fun `exposes the selected route stroke to talkback`() {
        setContent(artRecipe = ArtRecipe(routeStroke = StoryRouteStroke.NEON))

        compose.onNodeWithTag("story-tab-art").performClick()
        val node = compose.onNodeWithTag("art-route-stroke-neon").performScrollTo().fetchSemanticsNode()

        assertThat(node.config.getOrElse(SemanticsProperties.Selected) { false }).isTrue()
        compose.onNodeWithTag("art-route-stroke-neon")
            .assert(hasText("Neon"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `exposes swatch state to talkback`() {
        setContent(
            artRecipe = ArtRecipe(
                textColor = ArtColor.CYAN,
                routeColor = ArtColor.LIME,
                font = ArtFont.INTER,
                format = ArtFormat.PORTRAIT_4_5,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        val node = compose.onNodeWithTag("art-text-color-cyan").performScrollTo().fetchSemanticsNode()

        assertThat(node.config.getOrElse(SemanticsProperties.Selected) { false }).isTrue()
        compose.onNodeWithTag("art-text-color-cyan")
            .assert(hasContentDescription("Cor do texto: ciano"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun `selects a font`() {
        var font: ArtFont? = null
        setContent(onFont = { font = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-font-anton").performScrollTo().performClick()

        assertThat(font).isEqualTo(ArtFont.ANTON)
    }

    @Test
    fun `shows the single font preview of the selected family`() {
        setContent(artRecipe = ArtRecipe(font = ArtFont.BEBAS_NEUE))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-font-preview").performScrollTo().assertIsDisplayed()
        // One in the selected pill, one in the single preview.
        compose.onAllNodesWithText("Bebas Neue").fetchSemanticsNodes().size.let { count ->
            org.assertj.core.api.Assertions.assertThat(count).isEqualTo(2)
        }
    }

    @Test
    fun `enables share and save without a route`() {
        setContent(plan = plan().copy(route = RouteData(emptyList())))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-share").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("art-save").assertIsEnabled()
        compose.onNodeWithTag("art-preview-empty").assertDoesNotExist()
        compose.onNodeWithTag("art-no-route").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `enables the ctas with a route`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-share").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("art-save").assertIsEnabled()
    }

    @Test
    fun `labels the transparent background and toggles the checker`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("Fundo transparente").assertIsDisplayed()
        compose.onNodeWithTag("art-checker-light").performScrollTo().performClick()
        compose.onNodeWithTag("art-checker-dark").assertIsDisplayed()
    }

    @Test
    fun `describes the preview to talkback`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasContentDescription(
                "Prévia da arte 4:5, texto branco, traçado lima, fonte Inter, fundo transparente, layout Topo, texto 100%",
            ),
        ).assertExists()
    }

    @Test
    fun `toggles art save as default and resets the recipe`() {
        var save: Boolean? = null
        var reset = false
        setContent(onArtSaveAsDefault = { save = it }, onArtReset = { reset = true })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-save-default").performScrollTo().performClick()
        compose.onNodeWithTag("art-reset-recipe").performScrollTo().performClick()

        assertThat(save).isFalse()
        assertThat(reset).isTrue()
    }

    @Test
    fun `keeps art controls at forty eight dp touch targets`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-format-square").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-extra-date").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-text-color-lime").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-route-stroke-dotted").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-font-anton").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-template-top").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-block-distance").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-save-default").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `exporting keeps the ctas busy and disabled`() {
        setContent(artExport = ArtExportUiState.Exporting(forShare = true))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("Compartilhando…").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-share").assertIsNotEnabled()
        compose.onNodeWithTag("art-save").assertIsNotEnabled()
        compose.onNodeWithText("Compartilhar").assertDoesNotExist()
    }

    @Test
    fun `the saving state names the save target`() {
        setContent(artExport = ArtExportUiState.Exporting(forShare = false))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("Salvando…").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-share").assertIsNotEnabled()
        compose.onNodeWithText("Compartilhando…").assertDoesNotExist()
    }

    @Test
    fun `sharing art announces a polite generating status while busy`() {
        setContent(artExport = ArtExportUiState.Exporting(forShare = true))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-export-status").performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Gerando arte…")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("art-share-progress").performScrollTo().assertExists()
    }

    @Test
    fun `saving art announces a polite saving status while busy`() {
        setContent(artExport = ArtExportUiState.Exporting(forShare = false))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-export-status").performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Salvando arte…")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("art-save-progress").performScrollTo().assertExists()
    }

    @Test
    fun `art preview loading describes the spinner and shows the visible copy`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ArtPreviewLoading()
            }
        }

        compose.onNodeWithTag("art-preview-loading").assertIsDisplayed()
        compose.onNode(hasContentDescription("Carregando prévia da arte")).assertIsDisplayed()
        compose.onNodeWithText("Carregando prévia…").assertIsDisplayed()
    }

    @Test
    fun `art preview error announces the failure and retries`() {
        var retried = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                ArtPreviewError(onRetry = { retried++ })
            }
        }

        compose.onNodeWithTag("art-preview-error").assertIsDisplayed()
        compose.onNodeWithText("A prévia falhou.")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("art-retry")
            .assertIsDisplayed()
            .assert(hasText("Recarregar prévia"))
            .performClick()

        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun `a saved png confirms the gallery path`() {
        setContent(
            artExport = ArtExportUiState.Done(
                uri = android.net.Uri.parse("content://media/external/images/1"),
                savedToGallery = true,
                forShare = false,
                reused = false,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-export-done").performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun `a done share export hands the uri to the share sheet once`() {
        val shared = mutableListOf<android.net.Uri>()
        var consumed = 0
        setContent(
            artExport = ArtExportUiState.Done(
                uri = android.net.Uri.parse("content://media/external/images/1"),
                savedToGallery = true,
                forShare = true,
                reused = true,
            ),
            onShare = { shared.add(it) },
            onShareConsumed = { consumed += 1 },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitForIdle()

        assertThat(shared).hasSize(1)
        assertThat(consumed).isEqualTo(1)
    }

    @Test
    fun `returning to the art tab does not replay a consumed share`() {
        val exportState = mutableStateOf<ArtExportUiState>(ArtExportUiState.Idle)
        val shared = mutableListOf<android.net.Uri>()
        setContent(
            exportState = exportState,
            onShare = { shared.add(it) },
            onShareConsumed = { exportState.value = ArtExportUiState.Idle },
        )
        compose.onNodeWithTag("story-tab-art").performClick()

        exportState.value = ArtExportUiState.Done(
            uri = android.net.Uri.parse("content://media/external/images/1"),
            savedToGallery = true,
            forShare = true,
            reused = false,
        )
        compose.waitForIdle()
        assertThat(shared).hasSize(1)

        compose.onNodeWithTag("story-tab-video").performClick()
        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitForIdle()

        assertThat(shared).hasSize(1)
    }

    @Test
    fun `a done instagram share hands the sticker uri to the instagram action`() {
        InstagramStoryShare.availabilityOverride = true
        val sticker = android.net.Uri.parse("content://com.meucoach.app.fileprovider/art/arte.png")
        val fallback = android.net.Uri.parse("content://media/external/images/1")
        var handedSticker: android.net.Uri? = null
        var handedFallback: android.net.Uri? = null
        setContent(
            artExport = ArtExportUiState.Done(
                uri = fallback,
                savedToGallery = true,
                forShare = true,
                reused = false,
                target = ArtShareTarget.INSTAGRAM,
                shareUri = sticker,
            ),
            onShareInstagram = { stickerUri, fallbackUri ->
                handedSticker = stickerUri
                handedFallback = fallbackUri
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitForIdle()

        assertThat(handedSticker).isEqualTo(sticker)
        assertThat(handedFallback).isEqualTo(fallback)
    }

    @Test
    fun `the instagram action is shown only for transparent art when available`() {
        InstagramStoryShare.availabilityOverride = true
        var clicked = 0
        setContent(onInstagramShareClick = { clicked += 1 })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-share-instagram").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-share-instagram").performClick()

        assertThat(clicked).isEqualTo(1)
    }

    @Test
    fun `the instagram action is hidden in photo mode`() {
        InstagramStoryShare.availabilityOverride = true
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-share-instagram").assertDoesNotExist()
    }

    @Test
    fun `the instagram action is hidden when the app is not configured`() {
        InstagramStoryShare.availabilityOverride = null
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-share-instagram").assertDoesNotExist()
    }

    @Test
    fun `the foto viva share is offered with a photo and a route`() {
        var shared = false
        var saved = false
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onFilmShareClick = { shared = true },
            onFilmSave = { saved = true },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-share").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("photo-film-share").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("photo-film-save").assertIsEnabled()
        compose.onNodeWithTag("photo-film-save").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("photo-film-share").performScrollTo().performClick()
        compose.onNodeWithTag("photo-film-save").performScrollTo().performClick()

        assertThat(shared).isTrue()
        assertThat(saved).isTrue()
    }

    @Test
    fun `the foto viva explains a missing route`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            plan = null,
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-no-gps").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("photo-film-share").assertDoesNotExist()
    }

    @Test
    fun `the foto viva asks for a photo in transparent mode`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-no-photo").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("photo-film-share").assertDoesNotExist()
    }

    @Test
    fun `the foto viva shows progress with cancel`() {
        var cancelled = false
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            film = PhotoFilmExportUiState.Exporting(progress = 0.4f, forShare = true),
            onFilmCancel = { cancelled = true },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("Gerando vídeo… 40%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("photo-film-cancel").performScrollTo().performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `foto viva progress exposes range and a polite live region`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            film = PhotoFilmExportUiState.Exporting(progress = 0.4f, forShare = true),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-progress").performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Gerando vídeo… 40%")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assert(
                SemanticsMatcher("progress 0.4 in 0..1") { node ->
                    val info = if (node.config.contains(SemanticsProperties.ProgressBarRangeInfo)) {
                        node.config[SemanticsProperties.ProgressBarRangeInfo]
                    } else {
                        null
                    }
                    info != null && info.current == 0.4f && info.range == 0f..1f
                },
            )
        compose.onNodeWithTag("photo-film-share-progress").performScrollTo().assertExists()
    }

    @Test
    fun `foto viva save progress keeps its spinner and disables the actions`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            film = PhotoFilmExportUiState.Exporting(progress = 1.4f, forShare = false),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-progress").performScrollTo()
            .assertTextEquals("Gerando vídeo… 100%")
            .assert(
                SemanticsMatcher("clamped progress in 0..1") { node ->
                    val info = if (node.config.contains(SemanticsProperties.ProgressBarRangeInfo)) {
                        node.config[SemanticsProperties.ProgressBarRangeInfo]
                    } else {
                        null
                    }
                    info != null && info.current == 1f && info.range == 0f..1f
                },
            )
        compose.onNodeWithTag("photo-film-save-progress").performScrollTo().assertExists()
        compose.onNodeWithTag("photo-film-share").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("photo-film-save").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `film preview loading shows copy and describes its spinner`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, _, _ -> awaitCancellation() },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-preview-loading").performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("Carregando prévia da foto viva")).assertExists()
        compose.onNodeWithTag("photo-film-preview").assertExists()
    }

    @Test
    fun `film preview error retries through the accessible button`() {
        var retried = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                FilmPreviewError(onRetry = { retried++ })
            }
        }

        compose.onNodeWithTag("photo-film-preview-error").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível preparar a prévia.").assertIsDisplayed()
        compose.onNodeWithTag("photo-film-preview-retry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Tentar prévia de novo"))
            .performClick()

        assertThat(retried).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `film preview loading and error copy does not clip at 200 percent`() {
        val failed = mutableStateOf(false)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (failed.value) {
                            FilmPreviewError(onRetry = { failed.value = false })
                        } else {
                            FilmPreviewLoading()
                        }
                    }
                }
            }
        }

        val root = compose.onRoot().fetchSemanticsNode()
        val density = root.layoutInfo.density.density

        compose.onNodeWithTag("photo-film-preview-loading").assertIsDisplayed()
        val loading = compose.onNodeWithTag("photo-film-preview-loading").fetchSemanticsNode()
        assertThat(loading.size.height.toFloat()).isGreaterThanOrEqualTo(24.dp.value * density)
        assertThat(loading.boundsInRoot.right).isLessThanOrEqualTo(root.boundsInRoot.right + 0.5f)

        failed.value = true
        compose.waitForIdle()

        compose.onNodeWithTag("photo-film-preview-error").assertIsDisplayed()
        val error = compose.onNodeWithTag("photo-film-preview-error").fetchSemanticsNode()
        val errorRootBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertThat(error.size.height.toFloat()).isGreaterThanOrEqualTo(24.dp.value * density)
        assertThat(error.boundsInRoot.right).isLessThanOrEqualTo(errorRootBounds.right + 0.5f)
        val retry = compose.onNodeWithTag("photo-film-preview-retry")
        retry.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertThat(retry.fetchSemanticsNode().boundsInRoot.bottom)
            .isLessThanOrEqualTo(errorRootBounds.bottom + 0.5f)
        retry.performClick()
        assertThat(failed.value).isFalse()
    }

    @Test
    fun `a failed foto viva asks for a retry`() {
        var retried = false
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            film = PhotoFilmExportUiState.Error("Não foi possível gerar o vídeo da foto viva. Tente novamente."),
            onFilmRetry = { retried = true },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-error").performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        // The error snackbar overlays the bottom CTA once the chrome
        // collapses (larger viewport shifts the retry under the snackbar);
        // the semantics click still verifies the retry callback without
        // depending on touch hit-testing through the overlay.
        compose.onNodeWithTag("photo-film-retry").performScrollTo()
        compose.onNodeWithTag("photo-film-retry").performSemanticsAction(SemanticsActions.OnClick)

        assertThat(retried).isTrue()
    }

    @Test
    fun `a saved foto viva shows the gallery confirmation`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            film = PhotoFilmExportUiState.Done(
                uri = android.net.Uri.parse("content://media/external/video/1"),
                savedToGallery = true,
                forShare = false,
                reused = false,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-done").performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun `the foto viva preview renders the film frame with the time`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, _, _ -> solidPhoto() },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-preview").performScrollTo()
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("photo-film-preview-ready").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("photo-film-preview-ready").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("photo-film-time").performScrollTo().assertTextEquals("0:00 / 0:07")
    }

    @Test
    fun `foto viva preview does not decode the video photo until scrolled into view`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        val requests = mutableListOf<Pair<ArtFormat, Int>>()
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, format, width ->
                requests += format to width
                solidPhoto()
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("photo-film-preview").assertExists()
        assertThat(requests.any { it.first == ArtFormat.PORTRAIT_9_16 }).isFalse()

        compose.onNodeWithTag("photo-film-preview").performScrollTo()
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("photo-film-preview-ready").fetchSemanticsNodes().isNotEmpty()
        }
        assertThat(requests.any { it.first == ArtFormat.PORTRAIT_9_16 }).isTrue()
    }

    @Test
    fun `art preview and photo thumbnail share a single photo decode`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        val requests = mutableListOf<Pair<ArtFormat, Int>>()
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, format, width ->
                requests += format to width
                solidPhoto()
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("art-preview-ready-inter").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("art-photo-change").performScrollTo()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("art-photo-thumbnail").fetchSemanticsNodes().isNotEmpty()
        }

        assertThat(requests.count { it.first == ArtFormat.PORTRAIT_4_5 && it.second == 540 }).isEqualTo(1)
    }

    @Test
    fun `film preview error is published as state and retry recovers`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        var fail = true
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, format, _ ->
                if (format == ArtFormat.PORTRAIT_9_16 && fail) {
                    throw IllegalStateException("boom")
                }
                solidPhoto()
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-preview").performScrollTo()
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("photo-film-preview-error").fetchSemanticsNodes().isNotEmpty()
        }
        fail = false
        compose.onNodeWithTag("photo-film-preview-retry").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("photo-film-preview-ready").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `cancelled photo preview stays loading instead of showing an error`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        var called = false
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, _, _ ->
                called = true
                throw kotlinx.coroutines.CancellationException("cancelled")
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { called }
        compose.waitForIdle()

        compose.onNodeWithTag("art-preview-error").assertDoesNotExist()
        compose.onNodeWithTag("art-preview-loading").assertExists()
    }

    @Test
    fun `the foto viva preview plays pauses and shows the time`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, _, _ -> solidPhoto() },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("photo-film-play").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Pausar prévia").assertExists()
        compose.mainClock.advanceTimeBy(2_000L)
        compose.onNodeWithText("0:00 / 0:07", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("photo-film-play").performClick()
        compose.onNodeWithContentDescription("Reproduzir prévia").assertExists()
    }

    @Test
    fun `the foto viva scrub seeks the time`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onLoadPhoto = { _, _, _ -> solidPhoto() },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        // SetProgress takes the absolute value in the slider range (0..7 s).
        compose.onNodeWithTag("photo-film-scrub").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(3.5f) }

        compose.onNodeWithTag("photo-film-time").assertTextEquals("0:03 / 0:07")
    }

    private fun solidPhoto(): android.graphics.Bitmap =
        android.graphics.Bitmap.createBitmap(540, 960, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.DKGRAY)
        }

    @Test
    fun `a stale export asks for a new render`() {
        setContent(artExport = ArtExportUiState.Stale)

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-export-stale").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `switching the font re-renders the preview with the new family`() {
        val recipeState = mutableStateOf(ArtRecipe(font = ArtFont.INTER))
        setContent(recipeState = recipeState)
        compose.onNodeWithTag("story-tab-art").performClick()

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("art-preview-ready-inter").fetchSemanticsNodes().isNotEmpty()
        }

        recipeState.value = recipeState.value.copy(font = ArtFont.ANTON)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("art-preview-ready-anton").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `the art tab explains the poster and the transparent art`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-poster-vs-art").assertIsDisplayed()
        compose.onNodeWithText(
            "Pôster automático: opaco, nasce com o vídeo. " +
                "Arte: transparente (PNG) ou com sua foto (JPG).",
        ).assertIsDisplayed()
    }

    @Test
    fun `the format badge names both dimensions`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-format-badge").assertIsDisplayed()
        compose.onNodeWithText("1080×1350").assertIsDisplayed()
    }

    @Test
    fun `the fixed preview remains visible while editing colors and fonts`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-text-color-cyan").performScrollTo()
        compose.onNodeWithTag("art-preview").assertIsDisplayed()
        compose.onNodeWithTag("art-font-anton").performScrollTo()
        compose.onNodeWithTag("art-preview").assertIsDisplayed()
    }

    @Test
    fun `the selected swatch label names the color`() {
        setContent(artRecipe = ArtRecipe(textColor = ArtColor.CYAN, routeColor = ArtColor.CORAL))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-text-color-selected").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Selecionada: ciano").assertExists()
        compose.onNodeWithTag("art-route-color-selected").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Selecionada: coral").assertExists()
    }

    @Test
    fun `swatches expose the radio role`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        val node = compose.onNodeWithTag("art-text-color-lime").performScrollTo().fetchSemanticsNode()

        assertThat(node.config.getOrElse(SemanticsProperties.Role) { androidx.compose.ui.semantics.Role.Button })
            .isEqualTo(androidx.compose.ui.semantics.Role.RadioButton)
    }

    @Test
    fun `swatch group titles are headings`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        val node = compose.onNodeWithText("Cor do texto").performScrollTo().fetchSemanticsNode()

        assertThat(node.config.contains(SemanticsProperties.Heading)).isTrue()
    }

    @Test
    fun `a check tint always wins the contrast against the swatch`() {
        ArtColor.entries.forEach { color ->
            val tint = checkTint(color)
            val tintArgb = if (tint == androidx.compose.ui.graphics.Color.White) {
                0xFFFFFFFF.toInt()
            } else {
                0xFF000000.toInt()
            }
            assertThat(com.meucoach.app.story.ArtContrast.ratio(tintArgb, color.argb)).isGreaterThanOrEqualTo(3.0)
        }
    }

    @Test
    fun `the third extra tile explains the limit instead of the missing data`() {
        setContent(artRecipe = ArtRecipe(extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR)))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-extra-cadence").performScrollTo()
            .assertIsNotEnabled()
            .assertIsNotSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNode(
            hasTestTag("art-extra-cadence") and
                hasText("Limite de 2 — desmarque uma para incluir", substring = true),
        ).assertExists()
    }

    @Test
    fun `exporting shows a spinner inside the busy cta`() {
        setContent(artExport = ArtExportUiState.Exporting(forShare = true))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-share-progress").performScrollTo().assertExists()
        compose.onNodeWithTag("art-share").assertIsNotEnabled()
        compose.onAllNodesWithTag("art-save-progress").assertCountEquals(0)
    }

    @Test
    fun `saving shows the spinner on the secondary cta only`() {
        setContent(artExport = ArtExportUiState.Exporting(forShare = false))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-save-progress").performScrollTo().assertExists()
        compose.onAllNodesWithTag("art-share-progress").assertCountEquals(0)
    }

    @Test
    fun `the preview description names the selected extras`() {
        setContent(artRecipe = ArtRecipe(extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR)))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasContentDescription(
                "Prévia da arte 4:5, texto branco, traçado lima, fonte Inter, " +
                    "extras data e fc média, fundo transparente, layout Topo, texto 100%",
            ),
        ).assertExists()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `the art tab remains usable at a 200 percent font scale on a narrow screen`() {
        setContent(
            artRecipe = ArtRecipe(extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR)),
            fontScale = 2f,
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-preview").assertIsDisplayed()
        compose.onNodeWithTag("art-checker-light").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-share").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `an export error explains and retries`() {
        var retried = false
        setContent(
            artExport = ArtExportUiState.Error(com.meucoach.app.story.StoryMessages.ART_EXPORT_FAILED),
            onRetry = { retried = true },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-export-error").performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        // Same snackbar overlay as the foto viva retry (see above): the
        // collapsed chrome shifts the retry under the snackbar, so the
        // touch click would hit the overlay instead of the button.
        compose.onNodeWithTag("art-export-retry").performScrollTo()
        compose.onNodeWithTag("art-export-retry").performSemanticsAction(SemanticsActions.OnClick)

        assertThat(retried).isTrue()
    }

    @Test
    fun `hides the tab segment while scrolled and restores it at the top`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()

        compose.onNodeWithTag("art-save").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-tab-segment").assertDoesNotExist()

        compose.onNodeWithTag("art-summary").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()
    }

    @Test
    fun `a saved jpg confirms the gallery path in a snackbar`() {
        setContent(
            artRecipe = ArtRecipe(
                background = ArtBackgroundMode.PHOTO,
                photo = ArtPhotoRef(
                    photoId = "123e4567-e89b-12d3-a456-426614174000",
                    activityId = "activity-1",
                ),
            ),
            artExport = ArtExportUiState.Done(
                uri = android.net.Uri.parse("content://media/external/images/1"),
                savedToGallery = true,
                forShare = false,
                reused = false,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        // Inline confirmation below the CTAs plus the snackbar on top.
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("JPG salvo em Pictures/MeuCoach.").fetchSemanticsNodes().size == 2
        }
    }

    @Test
    fun `a saved png confirms the gallery path in a snackbar`() {
        setContent(
            artExport = ArtExportUiState.Done(
                uri = android.net.Uri.parse("content://media/external/images/1"),
                savedToGallery = true,
                forShare = false,
                reused = false,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("PNG salvo em Pictures/MeuCoach.").fetchSemanticsNodes().size == 2
        }
    }

    @Test
    fun `a save failure surfaces in a snackbar`() {
        setContent(
            artExport = ArtExportUiState.Error(com.meucoach.app.story.StoryMessages.ART_EXPORT_FAILED),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Não foi possível gerar a imagem da arte. Tente novamente.")
                .fetchSemanticsNodes().size == 2
        }
    }

    @Test
    fun `rapid nudges on the extras block settle on a ready preview`() {
        // Device crash 2× (24/11/2026): the producer recycled the displayed
        // preview bitmap while Compose still drew it ("Canvas: trying to use
        // a recycled bitmap"). The JVM cannot reproduce the GPU race; this
        // test pins the scenario (rapid recipe churn with a photo) and the
        // fix is verified on device.
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        val recipe = mutableStateOf(
            ArtRecipe(
                background = ArtBackgroundMode.PHOTO,
                photo = photo,
                extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR),
            ),
        )
        setContent(
            recipeState = recipe,
            onNudge = { block, dx, dy ->
                val current = recipe.value.layout.offset(block)
                val desired = ArtOffset(
                    dx = (current.dx + dx).coerceIn(ArtOffset.MIN, ArtOffset.MAX),
                    dy = (current.dy + dy).coerceIn(ArtOffset.MIN, ArtOffset.MAX),
                )
                recipe.value = recipe.value.copy(
                    layout = recipe.value.layout.withOffset(block, desired),
                )
            },
            onLoadPhoto = { _, _, _ ->
                android.graphics.Bitmap.createBitmap(64, 48, android.graphics.Bitmap.Config.ARGB_8888)
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-block-extras").performScrollTo().performClick()
        repeat(15) {
            compose.onNodeWithTag("art-nudge-right").performClick()
        }
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("art-preview-ready-inter").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun setContent(
        artRecipe: ArtRecipe = ArtRecipe(),
        extraOptions: List<StoryExtraOption> = extraOptions(),
        plan: StoryPlan? = plan(),
        artExport: ArtExportUiState = ArtExportUiState.Idle,
        film: PhotoFilmExportUiState = PhotoFilmExportUiState.Idle,
        recipeState: State<ArtRecipe>? = null,
        exportState: State<ArtExportUiState>? = null,
        fontScale: Float = 1f,
        artSelectedBlock: ArtBlock = ArtBlock.DISTANCE,
        artMoveAllBlocks: Boolean = false,
        artPhotoBusy: Boolean = false,
        artPhotoError: String? = null,
        artMissingPhotoWarning: Boolean = false,
        artCropEditing: Boolean = false,
        artCropDraft: ArtPhotoCrop = ArtPhotoCrop(),
        artCropDraftState: State<ArtPhotoCrop>? = null,
        artPhotoQualityWarning: String? = null,
        artShowRemoveConfirm: Boolean = false,
        onFormat: (ArtFormat) -> Unit = {},
        onToggleExtra: (StoryExtra) -> Unit = {},
        onTextColor: (ArtColor) -> Unit = {},
        onRouteColor: (ArtColor) -> Unit = {},
        onRouteStroke: (StoryRouteStroke) -> Unit = {},
        onFont: (ArtFont) -> Unit = {},
        onArtSaveAsDefault: (Boolean) -> Unit = {},
        onArtReset: () -> Unit = {},
        onShare: (android.net.Uri) -> Unit = {},
        onFilmShareClick: () -> Unit = {},
        onFilmSave: () -> Unit = {},
        onFilmRetry: () -> Unit = {},
        onFilmCancel: () -> Unit = {},
        onInstagramShareClick: () -> Unit = {},
        onShareInstagram: (android.net.Uri?, android.net.Uri) -> Unit = { _, _ -> },
        onShareConsumed: () -> Unit = {},
        onRetry: () -> Unit = {},
        onBackground: (ArtBackgroundMode) -> Unit = {},
        onScrim: (ArtScrimMode) -> Unit = {},
        onTemplate: (ArtTemplate) -> Unit = {},
        onBlock: (ArtBlock) -> Unit = {},
        onSelectAllBlocks: () -> Unit = {},
        onNudge: (ArtBlock, Float, Float) -> Unit = { _, _, _ -> },
        onTextScale: (Int) -> Unit = {},
        onPickPhoto: (android.net.Uri?) -> Unit = {},
        onRetryPhoto: () -> Unit = {},
        onDismissPhotoError: () -> Unit = {},
        onDismissMissingPhoto: () -> Unit = {},
        onOpenCrop: () -> Unit = {},
        onCropChange: (Float, Float, Float) -> Unit = { _, _, _ -> },
        onCenterCrop: () -> Unit = {},
        onFrameCrop: () -> Unit = {},
        onApplyCrop: () -> Unit = {},
        onCancelCrop: () -> Unit = {},
        onRequestRemove: () -> Unit = {},
        onCancelRemove: () -> Unit = {},
        onRemovePhoto: () -> Unit = {},
        onLoadPhoto: (suspend (ArtPhotoRef, ArtFormat, Int) -> android.graphics.Bitmap?) = { _, _, _ -> null },
        onLoadCropSource: (suspend (ArtPhotoRef, Int) -> android.graphics.Bitmap?) = { _, _ -> null },
    ) {
        val filmState = MutableStateFlow(film)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                McTheme(darkTheme = true) {
                    StoryStudioContent(
                        state = StoryStudioUiState(
                            recipe = StoryRecipe(),
                            plan = plan,
                            artPlan = plan,
                            extras = extraOptions,
                            saveAsDefault = true,
                            artRecipe = recipeState?.value ?: artRecipe,
                            artExport = exportState?.value ?: artExport,
                            artSelectedBlock = artSelectedBlock,
                            artMoveAllBlocks = artMoveAllBlocks,
                            artPhotoBusy = artPhotoBusy,
                            artPhotoError = artPhotoError,
                            artMissingPhotoWarning = artMissingPhotoWarning,
                            artCropEditing = artCropEditing,
                            artCropDraft = artCropDraftState?.value ?: artCropDraft,
                            artPhotoQualityWarning = artPhotoQualityWarning,
                            artShowRemoveConfirm = artShowRemoveConfirm,
                        ),
                        avatar = null,
                        introSeen = true,
                        onClose = {},
                        onDismissIntro = {},
                        onPreset = {},
                        onToggleExtra = {},
                        onDuration = {},
                        onMapStyle = {},
                        onSaveAsDefault = {},
                        onReset = {},
                        onGenerate = {},
                        photoFilm = filmState,
                        artActions = ArtStudioActions(
                            onFormat = onFormat,
                            onToggleExtra = onToggleExtra,
                            onTextColor = onTextColor,
                            onRouteColor = onRouteColor,
                            onRouteStroke = onRouteStroke,
                            onFont = onFont,
                            onSaveAsDefault = onArtSaveAsDefault,
                            onReset = onArtReset,
                            onShare = onShare,
                            onFilmShareClick = onFilmShareClick,
                            onFilmSave = onFilmSave,
                            onFilmRetry = onFilmRetry,
                            onFilmCancel = onFilmCancel,
                            onInstagramShareClick = onInstagramShareClick,
                            onShareInstagram = onShareInstagram,
                            onShareConsumed = onShareConsumed,
                            onRetry = onRetry,
                            onBackground = onBackground,
                            onScrim = onScrim,
                            onTemplate = onTemplate,
                            onBlock = onBlock,
                            onSelectAllBlocks = onSelectAllBlocks,
                            onNudge = onNudge,
                            onTextScale = onTextScale,
                            onPickPhoto = onPickPhoto,
                            onRetryPhoto = onRetryPhoto,
                            onDismissPhotoError = onDismissPhotoError,
                            onDismissMissingPhoto = onDismissMissingPhoto,
                            onOpenCrop = onOpenCrop,
                            onCropChange = onCropChange,
                            onCenterCrop = onCenterCrop,
                            onFrameCrop = onFrameCrop,
                            onApplyCrop = onApplyCrop,
                            onCancelCrop = onCancelCrop,
                            onRequestRemove = onRequestRemove,
                            onCancelRemove = onCancelRemove,
                            onRemovePhoto = onRemovePhoto,
                            onLoadPhoto = onLoadPhoto,
                            onLoadCropSource = onLoadCropSource,
                        ),
                    )
                }
            }
        }
    }

    @Test
    fun `the background toggle switches between transparent and photo`() {
        var background: ArtBackgroundMode? = null
        setContent(onBackground = { background = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-background-photo").performScrollTo().performClick()

        assertThat(background).isEqualTo(ArtBackgroundMode.PHOTO)
    }

    @Test
    fun `transparent mode hides the photo card`() {
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.TRANSPARENT))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-photo-pick").assertDoesNotExist()
        compose.onNodeWithText("Fundo transparente").assertIsDisplayed()
    }

    @Test
    fun `the photo card appears in photo mode`() {
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-photo-label").assertIsDisplayed()
        compose.onNodeWithTag("art-photo-empty").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-photo-pick").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `photo mode hides the checker and shows the photo label`() {
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-photo-label").assertIsDisplayed()
        compose.onNodeWithTag("art-checker-dark").assertDoesNotExist()
    }

    @Test
    fun `photo mode without a photo disables the ctas with a reason`() {
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = null))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-share").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("art-save").assertIsNotEnabled()
        compose.onNodeWithTag("art-photo-required").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `photo mode ctas say salvar jpg`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithText("Salvar JPG").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Salvar PNG").assertDoesNotExist()
    }

    @Test
    fun `transparent ctas keep salvar png`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithText("Salvar PNG").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a done photo export confirms the jpg gallery path`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            artExport = ArtExportUiState.Done(
                uri = android.net.Uri.parse("content://media/external/images/1"),
                savedToGallery = true,
                forShare = false,
                reused = false,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-export-done").performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun `the position card exposes the movable logo block`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-block-brand").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Logo").assertExists()
    }

    @Test
    fun `the position card is always visible with templates and blocks`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-position-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-template-top").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-template-center").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-template-bottom").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-block-distance").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-nudge-up").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `selects the stacked template`() {
        var template: ArtTemplate? = null
        setContent(onTemplate = { template = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-template-stack").performScrollTo().performClick()

        assertThat(template).isEqualTo(ArtTemplate.STACK)
        compose.onNodeWithText("Empilhado").assertExists()
    }

    @Test
    fun `the stacked template keeps the art tab usable`() {
        setContent(artRecipe = ArtRecipe(layout = ArtLayout(template = ArtTemplate.STACK)))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-preview").assertIsDisplayed()
        compose.onNodeWithTag("art-template-stack").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("art-share").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `selects the poster template without faking the state`() {
        var template: ArtTemplate? = null
        setContent(onTemplate = { template = it })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-template-poster").performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Pôster"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()

        assertThat(template).isEqualTo(ArtTemplate.POSTER)
        compose.onNodeWithTag("art-template-poster").assertIsNotSelected()
    }

    @Test
    fun `the poster template is exposed as selected to talkback`() {
        setContent(artRecipe = ArtRecipe(layout = ArtLayout(template = ArtTemplate.POSTER)))

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-template-poster").performScrollTo()
            .assertIsSelected()
            .assert(hasText("Pôster"))
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        compose.onNodeWithTag("art-template-top").performScrollTo().assertIsNotSelected()
    }

    @Test
    fun `the preview description names the poster layout`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(
                background = ArtBackgroundMode.PHOTO,
                photo = photo,
                font = ArtFont.GEIST,
                textColor = ArtColor.WHITE,
                routeColor = ArtColor.CORAL,
                scrim = ArtScrimMode.OFF,
                layout = ArtLayout(template = ArtTemplate.POSTER),
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasContentDescription(
                "Prévia da arte 4:5, texto branco, traçado coral, fonte Geist, " +
                    "fundo foto, métricas sem faixa escura, layout Pôster, texto 100%",
            ),
        ).assertExists()
    }

    @Test
    fun `photo mode explicitly toggles the scrim`() {
        var scrim: ArtScrimMode? = null
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            onScrim = { scrim = it },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-scrim-off").performScrollTo().performClick()

        assertThat(scrim).isEqualTo(ArtScrimMode.OFF)
        compose.onNodeWithText("Sem a faixa, o texto fica direto na foto; confira se está legível.")
            .assertExists()
    }

    @Test
    fun `no gps names the sport icon in the preview description`() {
        val routeless = plan().copy(route = RouteData(emptyList()))
        setContent(plan = routeless)

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasContentDescription(
                "Prévia da arte 4:5, texto branco, traçado lima, fonte Inter, " +
                    "fundo transparente, layout Topo, texto 100%, sem rota GPS, ícone de corrida",
            ),
        ).assertExists()
    }

    @Test
    fun `photo without scrim names the transparent metrics in the preview description`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(
                background = ArtBackgroundMode.PHOTO,
                photo = photo,
                scrim = ArtScrimMode.OFF,
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasContentDescription(
                "Prévia da arte 4:5, texto branco, traçado lima, fonte Inter, " +
                    "fundo foto, métricas sem faixa escura, layout Topo, texto 100%",
            ),
        ).assertExists()
    }

    @Test
    fun `without an art plan the preview is empty and the ctas are disabled`() {
        setContent(plan = null)

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-preview-empty").assertIsDisplayed()
        compose.onNodeWithTag("art-share").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("art-save").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("art-no-data").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `templates expose the radio role`() {
        setContent(artRecipe = ArtRecipe(layout = ArtLayout(template = ArtTemplate.CENTER)))

        compose.onNodeWithTag("story-tab-art").performClick()
        val node = compose.onNodeWithTag("art-template-center").performScrollTo().fetchSemanticsNode()

        assertThat(node.config.getOrElse(SemanticsProperties.Selected) { false }).isTrue()
        assertThat(node.config.getOrElse(SemanticsProperties.Role) { Role.Button }).isEqualTo(Role.RadioButton)
    }

    @Test
    fun `nudge buttons name the block and direction`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasTestTag("art-nudge-up") and
                hasContentDescription("Mover distância para cima") and
                hasClickAction(),
        ).assertExists()
        compose.onNodeWithTag("art-nudge-up").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-nudge-down").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-nudge-left").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-nudge-right").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `a far nudge persists the clamped offset`() {
        var nudged: Triple<ArtBlock, Float, Float>? = null
        setContent(onNudge = { block, dx, dy -> nudged = Triple(block, dx, dy) })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-nudge-right").performScrollTo().performClick()

        assertThat(nudged?.first).isEqualTo(ArtBlock.DISTANCE)
        assertThat(nudged?.second ?: 0f).isCloseTo(0.02f, org.assertj.core.api.Assertions.within(0.001f))
    }

    @Test
    fun `the all pill selects every block together`() {
        var selectedAll = false
        setContent(onSelectAllBlocks = { selectedAll = true })

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-block-all").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-block-all").performScrollTo().performClick()

        assertThat(selectedAll).isTrue()
    }

    @Test
    fun `individual pills deselect when move-all is on`() {
        setContent(artMoveAllBlocks = true)

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-block-all").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("art-block-distance").performScrollTo().assertIsNotSelected()
        compose.onNodeWithTag("art-block-route").performScrollTo().assertIsNotSelected()
    }

    @Test
    fun `nudge with move-all names every block and still calls back`() {
        var nudged: Triple<ArtBlock, Float, Float>? = null
        setContent(
            artMoveAllBlocks = true,
            onNudge = { block, dx, dy -> nudged = Triple(block, dx, dy) },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNode(
            hasContentDescription("Mover todos os blocos para cima") and hasClickAction(),
        ).assertExists()
        compose.onNodeWithTag("art-nudge-up").performScrollTo().performClick()

        assertThat(nudged?.first).isEqualTo(ArtBlock.DISTANCE)
        assertThat(nudged?.third ?: 0f).isCloseTo(-0.02f, org.assertj.core.api.Assertions.within(0.001f))
    }

    @Test
    fun `hides the header while scrolled and restores it at the top`() {
        setContent()

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("story-studio-header").assertIsDisplayed()
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()

        compose.onNodeWithTag("art-save").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-studio-header").assertDoesNotExist()
        compose.onNodeWithTag("story-tab-segment").assertDoesNotExist()

        compose.onNodeWithTag("art-summary").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-studio-header").assertIsDisplayed()
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()
    }

    @Test
    fun `the text scale stepper labels the value and steps by five`() {
        var scale: Int? = null
        setContent(
            artRecipe = ArtRecipe(layout = ArtLayout(textScalePercent = 100)),
            onTextScale = { scale = it },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("Tamanho do texto: 100%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-text-scale-minus").performScrollTo()
            .assert(hasContentDescription("Diminuir tamanho do texto"))
            .assert(hasClickAction())
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-text-scale-plus").performScrollTo()
            .assert(hasContentDescription("Aumentar tamanho do texto"))
            .assert(hasClickAction())
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertThat(scale).isEqualTo(105)
    }

    @Test
    fun `the text scale stepper labels and disables the buttons at each limit`() {
        val recipe = mutableStateOf(
            ArtRecipe(layout = ArtLayout(textScalePercent = ArtLayout.MAX_TEXT_SCALE_PERCENT)),
        )
        setContent(recipeState = recipe)

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-text-scale-plus").performScrollTo()
            .assert(hasContentDescription("Aumentar tamanho do texto"))
            .assertIsNotEnabled()
        compose.onNodeWithTag("art-text-scale-minus").performScrollTo()
            .assert(hasContentDescription("Diminuir tamanho do texto"))
            .assertIsEnabled()

        recipe.value = recipe.value.copy(
            layout = ArtLayout(textScalePercent = ArtLayout.MIN_TEXT_SCALE_PERCENT),
        )
        compose.waitForIdle()
        compose.onNodeWithTag("art-text-scale-minus").performScrollTo()
            .assert(hasContentDescription("Diminuir tamanho do texto"))
            .assertIsNotEnabled()
        compose.onNodeWithTag("art-text-scale-plus").performScrollTo()
            .assert(hasContentDescription("Aumentar tamanho do texto"))
            .assertIsEnabled()
    }

    @Test
    fun `the preview description names mode template and scale`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(
                background = ArtBackgroundMode.PHOTO,
                photo = photo,
                layout = ArtLayout(template = ArtTemplate.CENTER, textScalePercent = 100),
            ),
        )

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNode(
            hasContentDescription(
                "Prévia da arte 4:5, texto branco, traçado lima, fonte Inter, " +
                    "fundo foto, métricas com faixa escura, layout Centro, texto 100%",
            ),
        ).assertExists()
    }

    @Test
    fun `photo mode without a photo shows the empty preview`() {
        setContent(artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = null))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-preview-photo-empty").assertIsDisplayed()
    }

    @Test
    fun `the crop editor exposes accessible controls`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            artCropEditing = true,
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-crop-preview").assertIsDisplayed()
        compose.onNodeWithTag("art-crop-up")
            .assert(hasContentDescription("Mover foco para cima") and hasClickAction())
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-crop-left")
            .assert(hasContentDescription("Mover foco para a esquerda") and hasClickAction())
        compose.onNodeWithTag("art-crop-zoom-in")
            .assert(hasContentDescription("Aproximar zoom") and hasClickAction())
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-crop-zoom-out")
            .assert(hasContentDescription("Afastar zoom") and hasClickAction())
            .assertIsNotEnabled()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("art-crop-center").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-crop-frame").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-crop-cancel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-crop-apply").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the crop zoom controls label their direction and call back`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        var crop: Triple<Float, Float, Float>? = null
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            artCropEditing = true,
            artCropDraft = ArtPhotoCrop(zoom = 2f),
            onCropChange = { x, y, zoom -> crop = Triple(x, y, zoom) },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-crop-zoom-in")
            .assert(hasContentDescription("Aproximar zoom"))
            .performClick()
        assertThat(crop?.third ?: 0f).isCloseTo(2.1f, org.assertj.core.api.Assertions.within(0.001f))
        compose.onNodeWithTag("art-crop-zoom-out")
            .assert(hasContentDescription("Afastar zoom"))
            .performClick()
        assertThat(crop?.third ?: 0f).isCloseTo(1.9f, org.assertj.core.api.Assertions.within(0.001f))
    }

    @Test
    fun `the crop preview loads the source once and focus or zoom does not reload it`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        val draft = mutableStateOf(ArtPhotoCrop())
        var sourceLoads = 0
        var cropLoads = 0
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            artCropEditing = true,
            artCropDraftState = draft,
            onCropChange = { x, y, zoom -> draft.value = ArtPhotoCrop(x, y, zoom) },
            onLoadPhoto = { _, _, _ ->
                cropLoads += 1
                solidPhoto()
            },
            onLoadCropSource = { _, width ->
                sourceLoads += 1
                assertThat(width).isEqualTo(CROP_SOURCE_MAX_WIDTH)
                android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888)
            },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasContentDescription("Prévia do enquadramento"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("art-crop-zoom-in").performClick()
        compose.onNodeWithTag("art-crop-zoom-in").performClick()
        compose.onNodeWithTag("art-crop-left").performClick()
        compose.onNodeWithTag("art-crop-up").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("art-crop-preview")
            .assert(hasContentDescription("Prévia do enquadramento"))
        assertThat(sourceLoads).isEqualTo(1)
        assertThat(cropLoads).isZero()
    }

    @Test
    fun `the crop zoom in disables at the maximum zoom`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            artCropEditing = true,
            artCropDraft = ArtPhotoCrop(zoom = ArtPhotoCrop.MAX_ZOOM),
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-crop-zoom-in")
            .assert(hasContentDescription("Aproximar zoom"))
            .assertIsNotEnabled()
        compose.onNodeWithTag("art-crop-zoom-out")
            .assert(hasContentDescription("Afastar zoom"))
            .assertIsEnabled()
    }

    @Test
    fun `the remove confirmation names the fallback`() {
        val photo = ArtPhotoRef(
            photoId = "123e4567-e89b-12d3-a456-426614174000",
            activityId = "activity-1",
        )
        var removed = false
        setContent(
            artRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO, photo = photo),
            artShowRemoveConfirm = true,
            onRemovePhoto = { removed = true },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithText("Remover a foto?").assertIsDisplayed()
        compose.onNodeWithText("A arte volta ao fundo transparente.").assertIsDisplayed()
        compose.onNodeWithTag("art-photo-confirm-remove").performClick()

        assertThat(removed).isTrue()
    }

    @Test
    fun `a photo error shows a retry without technical detail`() {
        setContent(artPhotoError = "Não foi possível ler a foto. Tente outra imagem.")

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-photo-error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("art-photo-retry").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the contrast warning is shown as a warning callout`() {
        setContent(artRecipe = ArtRecipe(textColor = ArtColor.BLACK, routeColor = ArtColor.BLACK))

        compose.onNodeWithTag("story-tab-art").performClick()

        compose.onNodeWithTag("art-contrast-warning").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Atenção ao contraste").assertExists()
        compose.onNodeWithText("pouco contraste", substring = true).assertExists()
    }

    @Test
    fun `the missing photo warning is a callout that can be dismissed`() {
        var dismissed = false
        setContent(
            artMissingPhotoWarning = true,
            onDismissMissingPhoto = { dismissed = true },
        )

        compose.onNodeWithTag("story-tab-art").performClick()
        compose.onNodeWithTag("art-photo-missing").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(ActivityDetailViewModel.PHOTO_MISSING_WARNING).assertExists()
        compose.onNodeWithTag("art-photo-missing-dismiss").performScrollTo().performClick()

        assertThat(dismissed).isTrue()
    }

    private fun extraOptions(unavailable: Set<StoryExtra> = emptySet()): List<StoryExtraOption> =
        StoryExtra.entries.map { extra ->
            if (extra in unavailable) {
                StoryExtraOption(
                    extra = extra,
                    label = StoryMetricCatalog.label(extra),
                    isAvailable = false,
                    reason = "sem FC",
                )
            } else {
                StoryExtraOption(
                    extra = extra,
                    label = StoryMetricCatalog.label(extra),
                    isAvailable = true,
                )
            }
        }

    private fun plan(): StoryPlan =
        checkNotNull(StoryPlanCalculator.calculate(ActivityDetailTestData.activity().imported))
}
