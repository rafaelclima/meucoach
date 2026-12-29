package com.meucoach.app.ui.activitydetail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.app.story.ArtContrast
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryMetricCatalog
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryStudioContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `preview empty state explains missing GPS`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                StoryPreviewSurface(
                    state = StoryPreviewState.Empty,
                    imageHeight = 240.dp,
                    contentDescription = "Prévia",
                )
            }
        }

        compose.onNodeWithTag("story-preview-empty").assertIsDisplayed()
        compose.onNodeWithText("Prévia indisponível sem rota GPS.").assertIsDisplayed()
    }

    @Test
    fun `preview loading state shows progress instead of an error`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                StoryPreviewSurface(
                    state = StoryPreviewState.Loading,
                    imageHeight = 240.dp,
                    contentDescription = "Prévia",
                )
            }
        }

        compose.onNodeWithTag("story-preview-loading").assertIsDisplayed()
        compose.onNodeWithText("Preparando prévia…").assertIsDisplayed()
        compose.onNodeWithText("Prévia indisponível sem rota GPS.").assertDoesNotExist()
    }

    @Test
    fun `preview error state is distinct from loading and empty`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                StoryPreviewSurface(
                    state = StoryPreviewState.Error,
                    imageHeight = 240.dp,
                    contentDescription = "Prévia",
                )
            }
        }

        compose.onNodeWithTag("story-preview-error").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível preparar a prévia.").assertIsDisplayed()
        compose.onNodeWithTag("story-preview-loading").assertDoesNotExist()
    }

    @Test
    fun `preview error retries through the accessible button`() {
        var retries = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                StoryPreviewSurface(
                    state = StoryPreviewState.Error,
                    imageHeight = 240.dp,
                    contentDescription = "Prévia",
                    onRetry = { retries++ },
                )
            }
        }

        compose.onNodeWithTag("story-preview-error").assertIsDisplayed()
        compose.onNodeWithTag("story-preview-retry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Tentar prévia de novo"))
            .performClick()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `preview empty and loading never offer a retry`() {
        val state = mutableStateOf<StoryPreviewState>(StoryPreviewState.Empty)
        compose.setContent {
            McTheme(darkTheme = true) {
                StoryPreviewSurface(
                    state = state.value,
                    imageHeight = 240.dp,
                    contentDescription = "Prévia",
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithTag("story-preview-empty").assertIsDisplayed()
        compose.onNodeWithTag("story-preview-retry").assertDoesNotExist()

        state.value = StoryPreviewState.Loading
        compose.waitForIdle()

        compose.onNodeWithTag("story-preview-loading").assertIsDisplayed()
        compose.onNodeWithTag("story-preview-retry").assertDoesNotExist()
    }

    @Test
    fun `preview loading spinner describes itself and keeps the visible copy`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                StoryPreviewSurface(
                    state = StoryPreviewState.Loading,
                    imageHeight = 240.dp,
                    contentDescription = "Prévia",
                )
            }
        }

        compose.onNodeWithTag("story-preview-loading").assertIsDisplayed()
        compose.onNode(hasContentDescription("Carregando prévia do story")).assertIsDisplayed()
        compose.onNodeWithText("Preparando prévia…").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `preview placeholders fill the width at 200 percent without clipping`() {
        val state = mutableStateOf<StoryPreviewState>(StoryPreviewState.Empty)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    StoryPreviewSurface(
                        state = state.value,
                        imageHeight = 240.dp,
                        contentDescription = "Prévia",
                        onRetry = {},
                    )
                }
            }
        }

        fun assertPanel(tag: String, text: String) {
            val panel = compose.onNodeWithTag(tag).fetchSemanticsNode()
            val panelBounds = panel.boundsInRoot
            val density = panel.layoutInfo.density.density
            val copy = compose.onNodeWithText(text).fetchSemanticsNode()
            assertThat(panelBounds.width).isGreaterThanOrEqualTo(300.dp.value * density)
            assertThat(copy.size.width).isLessThanOrEqualTo(panelBounds.width.toInt())
            assertThat(copy.size.height).isLessThanOrEqualTo(panelBounds.height.toInt())
            assertThat(copy.boundsInRoot.left).isGreaterThanOrEqualTo(panelBounds.left - 0.5f)
            assertThat(copy.boundsInRoot.top).isGreaterThanOrEqualTo(panelBounds.top - 0.5f)
            assertThat(copy.boundsInRoot.right).isLessThanOrEqualTo(panelBounds.right + 0.5f)
            assertThat(copy.boundsInRoot.bottom).isLessThanOrEqualTo(panelBounds.bottom + 0.5f)
            compose.onNodeWithText(text).assertIsDisplayed()
        }

        assertPanel("story-preview-empty", "Prévia indisponível sem rota GPS.")

        state.value = StoryPreviewState.Loading
        compose.waitForIdle()
        assertPanel("story-preview-loading", "Preparando prévia…")

        state.value = StoryPreviewState.Error
        compose.waitForIdle()
        assertPanel("story-preview-error", "Não foi possível preparar a prévia.")
        val errorBounds = compose.onNodeWithTag("story-preview-error").fetchSemanticsNode().boundsInRoot
        val retry = compose.onNodeWithTag("story-preview-retry")
        retry.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertThat(retry.fetchSemanticsNode().boundsInRoot.bottom)
            .isLessThanOrEqualTo(errorBounds.bottom + 0.5f)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `empty story preview grows in the studio at 200 percent on a narrow screen`() {
        setContent(plan = null, fontScale = 2f)

        val rootBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val panel = compose.onNodeWithTag("story-preview-empty").fetchSemanticsNode()
        val panelBounds = panel.boundsInRoot
        val density = panel.layoutInfo.density.density
        val copy = compose.onNodeWithText("Prévia indisponível sem rota GPS.").fetchSemanticsNode()

        assertThat(panelBounds.width).isGreaterThanOrEqualTo(200.dp.value * density)
        assertThat(panelBounds.width).isGreaterThanOrEqualTo(rootBounds.width * 0.5f)
        assertThat(panelBounds.height).isGreaterThanOrEqualTo(120.dp.value * density - 0.5f)
        assertThat(copy.size.width).isLessThanOrEqualTo(panelBounds.width.toInt())
        assertThat(copy.size.height).isLessThanOrEqualTo(panelBounds.height.toInt())
        assertThat(copy.boundsInRoot.left).isGreaterThanOrEqualTo(panelBounds.left - 0.5f)
        assertThat(copy.boundsInRoot.right).isLessThanOrEqualTo(panelBounds.right + 0.5f)
        assertThat(copy.boundsInRoot.bottom).isLessThanOrEqualTo(panelBounds.bottom + 0.5f)
        compose.onNodeWithText("Prévia indisponível sem rota GPS.").assertIsDisplayed()
    }

    @Test
    fun `tab segment exposes Role Tab`() {
        setContent()

        compose.onNodeWithTag("story-tab-video")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsSelected()
            .assert(hasText("Vídeo"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("story-tab-art")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsNotSelected()
            .assert(hasText("Arte"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `tab segment keeps 48 dp targets and switches at 200 percent`() {
        setContent(fontScale = 2f)

        compose.onNodeWithTag("story-tab-video")
            .assertHeightIsAtLeast(48.dp)
            .assertIsSelected()
        compose.onNodeWithTag("story-tab-art")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
            .assertIsSelected()
    }

    @Test
    fun `close button names the studio close action`() {
        setContent()

        compose.onNodeWithTag("story-studio-close")
            .assert(hasContentDescription("Fechar estúdio"))
            .assert(hasClickAction())
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `accent soft pills use neutral text with AA contrast in both themes`() {
        assertThat(ArtContrast.ratio(0xFFF4F6F7.toInt(), 0xFF2A3310.toInt()))
            .isGreaterThanOrEqualTo(4.5)
        assertThat(ArtContrast.ratio(0xFF0A0B0D.toInt(), 0xFFF1FBCB.toInt()))
            .isGreaterThanOrEqualTo(4.5)
    }

    @Test
    fun `preset cards expose radio role label and selection without state text`() {
        setContent()

        compose.onNodeWithTag("story-preset-essential").performScrollTo()
            .assertIsSelected()
            .assert(hasText("Essencial"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("story-preset-complete").performScrollTo()
            .assertIsNotSelected()
            .assert(hasText("Completo"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun `map style cards expose radio role label and selection without state text`() {
        setContent()

        compose.onNodeWithTag("story-map-meucoach_dark").performScrollTo()
            .assertIsSelected()
            .assert(hasText("Escuro"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("story-map-meucoach_light").performScrollTo()
            .assertIsNotSelected()
            .assert(hasText("Claro"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun `extra tiles expose checkable role and selection without state text`() {
        setContent(recipe = StoryRecipe(extras = listOf(StoryExtra.AVG_HR)))

        compose.onNodeWithTag("story-extra-avg_hr").performScrollTo()
            .assertIsSelected()
            .assert(hasText("FC média"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("story-extra-cadence").performScrollTo()
            .assertIsNotSelected()
            .assert(hasText("Cadência"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
    }

    @Test
    fun `preview frame segment exposes tab role and selection without state text`() {
        setContent()

        compose.onNodeWithTag("story-frame-opening")
            .assertIsSelected()
            .assert(hasText("Abertura"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("story-frame-km")
            .assertIsNotSelected()
            .assert(hasText("Km"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
    }

    @Test
    fun `shows the fixed essentials and the extra counter`() {
        setContent()

        compose.onNodeWithText("OBRIGATÓRIAS").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Distância · Ritmo médio · Tempo total").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("EXTRAS (0/2)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the fixed preview remains visible while editing the recipe`() {
        setContent()

        compose.onNodeWithTag("story-preview").assertIsDisplayed()
        compose.onNodeWithTag("story-generate").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-preview").assertIsDisplayed()
        compose.onNodeWithTag("story-map-meucoach_dark").performScrollTo()
        compose.onNodeWithTag("story-preview").assertIsDisplayed()
    }

    @Test
    fun `hides the tab segment while scrolled and restores it at the top`() {
        setContent()

        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()

        compose.onNodeWithTag("story-generate").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-tab-segment").assertDoesNotExist()

        // Back to the very top with overscroll-safe gestures on the scrollable
        // column itself: a no-arg swipe starts at the node top, which must be
        // inside the scrollable content (the root top is the fixed chrome).
        // The loop stops as soon as the segment is back instead of guessing
        // the distance.
        var attempts = 0
        while (
            compose.onAllNodesWithTag("story-tab-segment").fetchSemanticsNodes().isEmpty() &&
            attempts < 30
        ) {
            compose.onNodeWithTag("story-video-scroll").performTouchInput { swipeDown() }
            compose.waitForIdle()
            attempts++
        }
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()
    }

    @Test
    fun `hides the header while scrolled and restores it at the top`() {
        setContent()

        compose.onNodeWithTag("story-studio-header").assertIsDisplayed()
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()

        compose.onNodeWithTag("story-generate").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("story-studio-header").assertDoesNotExist()
        compose.onNodeWithTag("story-tab-segment").assertDoesNotExist()

        var attempts = 0
        while (
            compose.onAllNodesWithTag("story-studio-header").fetchSemanticsNodes().isEmpty() &&
            attempts < 30
        ) {
            compose.onNodeWithTag("story-video-scroll").performTouchInput { swipeDown() }
            compose.waitForIdle()
            attempts++
        }
        compose.onNodeWithTag("story-studio-header").assertIsDisplayed()
        compose.onNodeWithTag("story-tab-segment").assertIsDisplayed()
    }

    @Test
    fun `disables an extra without data and explains why`() {
        setContent(extraOptions = extraOptions(unavailable = setOf(StoryExtra.AVG_HR)))

        compose.onNodeWithTag("story-extra-avg_hr").performScrollTo()
        compose.onNodeWithTag("story-extra-avg_hr").assertIsNotEnabled()
        compose.onNodeWithText("FC média · sem FC").assertIsDisplayed()
    }

    @Test
    fun `toggles an available extra`() {
        var toggled: StoryExtra? = null
        setContent(onToggleExtra = { toggled = it })

        compose.onNodeWithTag("story-extra-cadence").performScrollTo().performClick()

        assertThat(toggled).isEqualTo(StoryExtra.CADENCE)
    }

    @Test
    fun `blocks a third extra`() {
        setContent(
            recipe = StoryRecipe(extras = listOf(StoryExtra.AVG_HR, StoryExtra.CADENCE)),
        )

        compose.onNodeWithTag("story-extra-date").performScrollTo()
        compose.onNodeWithTag("story-extra-date").assertIsNotEnabled()
        compose.onNodeWithText("EXTRAS (2/2)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `keeps a selected extra removable even when its data disappeared`() {
        var toggled: StoryExtra? = null
        setContent(
            recipe = StoryRecipe(extras = listOf(StoryExtra.AVG_HR)),
            extraOptions = extraOptions(unavailable = setOf(StoryExtra.AVG_HR)),
            onToggleExtra = { toggled = it },
        )

        compose.onNodeWithTag("story-extra-avg_hr").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-extra-avg_hr").performClick()

        assertThat(toggled).isEqualTo(StoryExtra.AVG_HR)
    }

    @Test
    fun `selects a preset`() {
        var preset: StoryPreset? = null
        setContent(onPreset = { preset = it })

        compose.onNodeWithTag("story-preset-physiological").performScrollTo().performClick()

        assertThat(preset).isEqualTo(StoryPreset.PHYSIOLOGICAL)
    }

    @Test
    fun `selects duration map style and route stroke`() {
        var duration: StoryDuration? = null
        var style: StoryMapStyle? = null
        var stroke: StoryRouteStroke? = null
        setContent(
            onDuration = { duration = it },
            onMapStyle = { style = it },
            onRouteStroke = { stroke = it },
        )

        compose.onNodeWithTag("story-duration-sec_45").performScrollTo().performClick()
        compose.onNodeWithTag("story-map-meucoach_light").performScrollTo().performClick()
        compose.onNodeWithTag("story-route-stroke-dotted").performScrollTo().performClick()

        assertThat(duration).isEqualTo(StoryDuration.SEC_45)
        assertThat(style).isEqualTo(StoryMapStyle.MEUCOACH_LIGHT)
        assertThat(stroke).isEqualTo(StoryRouteStroke.DOTTED)
    }

    @Test
    fun `chase disables the frantic durations`() {
        setContent(recipe = StoryRecipe(camera = StoryCameraMode.CHASE, duration = StoryDuration.SEC_45))

        compose.onNodeWithTag("story-duration-sec_15").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("story-duration-sec_30").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("story-duration-sec_45").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-duration-sec_60").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Perseguição 3D usa no mínimo 45 s", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `chase on a long run disables forty five and keeps sixty`() {
        setContent(
            recipe = StoryRecipe(camera = StoryCameraMode.CHASE, duration = StoryDuration.SEC_60),
            distanceKm = 12.0,
        )

        compose.onNodeWithTag("story-duration-sec_15").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("story-duration-sec_30").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("story-duration-sec_45").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("story-duration-sec_60").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-duration-auto").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `aerial keeps short durations on a long run`() {
        setContent(
            recipe = StoryRecipe(camera = StoryCameraMode.AERIAL, duration = StoryDuration.SEC_15),
            distanceKm = 12.0,
        )

        compose.onNodeWithTag("story-duration-sec_15").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-duration-sec_30").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-duration-sec_45").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-duration-sec_60").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("story-duration-auto").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `selects the 3d chase camera`() {
        var camera: StoryCameraMode? = null
        setContent(onCamera = { camera = it })

        compose.onNodeWithTag("story-camera-chase").performScrollTo().performClick()

        assertThat(camera).isEqualTo(StoryCameraMode.CHASE)
    }

    @Test
    fun `exposes the selected chase camera to talkback`() {
        setContent(recipe = StoryRecipe(camera = StoryCameraMode.CHASE))

        compose.onNodeWithTag("story-camera-chase").performScrollTo()
            .assertIsSelected()
            .assert(hasText("Perseguição 3D"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `exposes the selected route stroke to talkback`() {
        setContent(recipe = StoryRecipe(routeStroke = StoryRouteStroke.DASHED))

        compose.onNodeWithTag("story-route-stroke-dashed").performScrollTo()
            .assertIsSelected()
            .assert(hasText("Tracejado"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `shows the map options without satellite`() {
        setContent()

        compose.onNodeWithTag("story-map-meucoach_dark").performScrollTo()
        compose.onNodeWithText("Escuro").assertIsDisplayed()
        compose.onNodeWithText("Claro").assertIsDisplayed()
        compose.onNodeWithText("Terreno").assertIsDisplayed()
        compose.onNodeWithText("Satélite").assertDoesNotExist()
    }

    @Test
    fun `shows the first-run map notice and dismisses it`() {
        var dismissed = false
        setContent(introSeen = false, onDismissIntro = { dismissed = true })

        compose.onNodeWithText("Antes de gerar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Na primeira vez, baixamos o mapa", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("O mapa vem de um serviço público", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("região aproximada da rota", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("tiles", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Nenhuma coordenada exata sai do aparelho.", substring = true)
            .assertDoesNotExist()
        compose.onNodeWithTag("story-intro-dismiss").performScrollTo().performClick()

        assertThat(dismissed).isTrue()
    }

    @Test
    fun `explains the terrain download and the route-only preview`() {
        setContent(recipe = StoryRecipe(mapStyle = StoryMapStyle.TERRAIN))

        compose.onNodeWithText("Relevo do terreno: é baixado na primeira vez.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("A prévia desenha a rota; o mapa escolhido entra no vídeo.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `toggles save as default and resets the recipe`() {
        var save: Boolean? = null
        var reset = false
        setContent(onSaveAsDefault = { save = it }, onReset = { reset = true })

        compose.onNodeWithTag("story-save-default").performScrollTo().performClick()
        compose.onNodeWithTag("story-reset-recipe").performScrollTo().performClick()

        assertThat(save).isFalse()
        assertThat(reset).isTrue()
    }

    @Test
    fun `generates when the activity has a plan`() {
        var generated = false
        setContent(onGenerate = { generated = true })

        compose.onNodeWithTag("story-generate").performScrollTo().performClick()

        assertThat(generated).isTrue()
    }

    @Test
    fun `exposes headings selection and toggle state to TalkBack`() {
        setContent(recipe = StoryRecipe(extras = listOf(StoryExtra.AVG_HR)))

        compose.onNodeWithText("EXTRAS (1/2)").performScrollTo()
        val extras = compose.onNodeWithText("EXTRAS (1/2)").fetchSemanticsNode()
        val map = compose.onNodeWithText("MAPA").performScrollTo().fetchSemanticsNode()
        assertThat(extras.config.getOrElse(SemanticsProperties.Heading) { null }).isEqualTo(Unit)
        assertThat(map.config.getOrElse(SemanticsProperties.Heading) { null }).isEqualTo(Unit)
        compose.onNodeWithTag("story-extra-avg_hr").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("story-extra-cadence").performScrollTo().assertIsNotSelected()
        compose.onNodeWithTag("story-save-default").performScrollTo().assertIsOn()
    }

    @Test
    fun `describes the preview frame to TalkBack`() {
        setContent()

        // TST-02: the real preview render runs off Main; keep enough wall time
        // for loaded CI/desktop machines while waitUntil pumps the clock.
        compose.waitUntil(timeoutMillis = 20_000) {
            compose
                .onAllNodes(hasContentDescription("Prévia do story — Abertura"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNode(hasContentDescription("Prévia do story — Abertura")).assertIsDisplayed()
    }

    @Test
    fun `keeps story controls at forty eight dp touch targets`() {
        setContent()

        compose.onNodeWithTag("story-studio-close").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-frame-opening").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-preset-essential").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-extra-cadence").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-duration-auto").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-map-meucoach_dark").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-camera-aerial").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-route-stroke-dotted").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-save-default").performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("story-generate").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `disables generation without a gps plan`() {
        setContent(plan = null)

        compose.onNodeWithTag("story-generate").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Esta atividade não tem rota GPS suficiente para um story.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun setContent(
        recipe: StoryRecipe = StoryRecipe(),
        extraOptions: List<StoryExtraOption> = extraOptions(),
        plan: com.meucoach.core.domain.story.StoryPlan? = plan(),
        distanceKm: Double? = null,
        fontScale: Float = 1f,
        introSeen: Boolean = true,
        onDismissIntro: () -> Unit = {},
        onPreset: (StoryPreset) -> Unit = {},
        onToggleExtra: (StoryExtra) -> Unit = {},
        onDuration: (StoryDuration) -> Unit = {},
        onMapStyle: (StoryMapStyle) -> Unit = {},
        onCamera: (StoryCameraMode) -> Unit = {},
        onRouteStroke: (StoryRouteStroke) -> Unit = {},
        onSaveAsDefault: (Boolean) -> Unit = {},
        onReset: () -> Unit = {},
        onGenerate: () -> Unit = {},
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    StoryStudioContent(
                        state = StoryStudioUiState(
                            recipe = recipe,
                            plan = plan,
                            distanceKm = distanceKm,
                            extras = extraOptions,
                            saveAsDefault = true,
                        ),
                        avatar = null,
                        introSeen = introSeen,
                        onClose = {},
                        onDismissIntro = onDismissIntro,
                        onPreset = onPreset,
                        onToggleExtra = onToggleExtra,
                        onDuration = onDuration,
                        onMapStyle = onMapStyle,
                        onCamera = onCamera,
                        onRouteStroke = onRouteStroke,
                        onSaveAsDefault = onSaveAsDefault,
                        onReset = onReset,
                        onGenerate = onGenerate,
                    )
                }
            }
        }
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

    private fun plan() = StoryPlanCalculator.calculate(ActivityDetailTestData.activity().imported)
}
