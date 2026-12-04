package com.meucoach.app.story

import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryRecipe
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import javax.inject.Inject
import kotlin.math.roundToInt

private enum class ReplayPhase { PREPARING, RENDERING, DONE, ERROR }

/**
 * Foreground render screen for the 3D replay. It owns the MapView because a
 * live MapLibre camera cannot be animated in a background worker: the texture
 * must be attached to a window and presented frame by frame. The Activity is
 * portrait-locked and keeps the screen on; leaving the app cancels the render
 * with a clear message instead of leaving a partial MP4 behind.
 */
@AndroidEntryPoint
class StoryReplayActivity : ComponentActivity() {
    @Inject
    lateinit var planLoader: StoryPlanLoader

    @Inject
    lateinit var styleLoader: StoryMapStyleLoader

    @Inject
    internal lateinit var exporter: StoryReplayExporter

    private lateinit var mapView: MapView
    private lateinit var routeView: StoryReplayRouteView
    private var host: MapViewReplayHost? = null
    private var exportJob: Job? = null
    private lateinit var activityId: String
    private lateinit var recipe: StoryRecipe
    private lateinit var palette: StoryPalette
    private var exportStarted = false

    private var phase by mutableStateOf(ReplayPhase.PREPARING)
    private var progress by mutableFloatStateOf(0f)
    private var errorMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activityId = intent.getStringExtra(StoryReplayContract.EXTRA_ACTIVITY_ID)
            ?: return finishWithError("Atividade ausente.")
        recipe = parseRecipe() ?: return finishWithError("Receita do story inválida.")
        if (getSystemService(ActivityManager::class.java)?.isLowRamDevice == true) {
            return finishWithError(
                "O replay 3D precisa de mais memória neste aparelho. " +
                    "Volte e escolha a câmera Aérea.",
            )
        }
        palette = StoryPaletteCodec.decode(intent.getIntArrayExtra(StoryReplayContract.EXTRA_PALETTE))
            ?: return finishWithError("Cores do story inválidas.")

        MapLibre.getInstance(this)
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF0B0C0F.toInt()) }
        mapView = MapView(
            this,
            MapLibreMapOptions.createFromAttributes(this)
                .textureMode(true)
                .logoEnabled(false)
                .attributionEnabled(false)
                .compassEnabled(false),
        )
        val width = resources.displayMetrics.widthPixels
        val height = (width * 16f / 9f).roundToInt()
        val mapParams = FrameLayout.LayoutParams(width, height, Gravity.CENTER)
        root.addView(mapView, mapParams)
        routeView = StoryReplayRouteView(this, palette)
        root.addView(routeView, FrameLayout.LayoutParams(width, height, Gravity.CENTER))
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                McTheme(darkTheme = true) {
                    ReplayOverlay(
                        phase = phase,
                        progress = progress,
                        errorMessage = errorMessage,
                        onCancel = { cancelAndFinish() },
                        onRetry = { startExport() },
                    )
                }
            }
        }
        root.addView(
            compose,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        setContentView(root)
        mapView.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = cancelAndFinish()
            },
        )
    }

    override fun onPostResume() {
        super.onPostResume()
        if (!exportStarted && !isFinishing) {
            exportStarted = true
            startExport()
        }
    }

    private fun startExport() {
        if (exportJob?.isActive == true) return
        phase = ReplayPhase.PREPARING
        progress = 0f
        errorMessage = null
        exportJob = lifecycleScope.launch {
            var replayHost: MapViewReplayHost? = null
            try {
                val plan = planLoader.load(activityId, recipe)
                    ?: return@launch fail("Esta atividade não tem rota GPS suficiente para o replay 3D.")
                if (!styleLoader.hasNetwork()) {
                    return@launch fail("Conecte-se à internet para baixar o mapa do replay 3D.")
                }
                val styleJson = styleLoader.load(recipe.mapStyle)
                val geometry = StoryRouteGeometry.from(plan.geoPoints)
                    ?: return@launch fail("A rota não tem extensão suficiente para o replay 3D.")
                val createdHost = MapViewReplayHost(
                    mapView = mapView,
                    plan = plan,
                    geometry = geometry,
                    styleJson = styleJson,
                )
                replayHost = createdHost
                createdHost.previewListener = { points, breaks, marker -> routeView.update(points, breaks, marker) }
                host = createdHost
                createdHost.prepare()
                phase = ReplayPhase.RENDERING
                val result = exporter.export(
                    host = createdHost,
                    plan = plan,
                    palette = palette,
                    recipe = recipe,
                    onProgress = { value ->
                        // The encoder loop runs off the main thread; Compose state
                        // must be published on the main thread.
                        withContext(Dispatchers.Main) { progress = value }
                    },
                    isCancelled = { !isActive },
                )
                phase = ReplayPhase.DONE
                setResult(
                    RESULT_OK,
                    Intent()
                        .putExtra(StoryReplayContract.RESULT_VIDEO_URI, result.uri.toString())
                        .putExtra(StoryReplayContract.RESULT_SAVED_TO_GALLERY, result.savedToGallery)
                        .putExtra(StoryReplayContract.RESULT_COVER_URI, result.coverUri?.toString())
                        .putExtra(StoryReplayContract.RESULT_POSTER_URI, result.posterUri?.toString()),
                )
                finish()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                fail(error.message ?: "Não foi possível gerar o replay 3D.")
            } finally {
                // Idempotent: the exporter releases its own reference too. This
                // covers failures before the exporter starts and a destroyed
                // Activity, without ever recycling a buffer the encoder still
                // owns.
                replayHost?.release()
                host = null
            }
        }
    }

    private fun fail(message: String) {
        phase = ReplayPhase.ERROR
        errorMessage = message
    }

    private fun finishWithError(message: String) {
        setResult(RESULT_CANCELED, Intent().putExtra(StoryReplayContract.RESULT_ERROR, message))
        finish()
    }

    private fun cancelAndFinish() {
        exportJob?.cancel()
        setResult(RESULT_CANCELED)
        finish()
    }

    private fun parseRecipe(): StoryRecipe? =
        StoryRecipeCodec.decode(intent.getStringExtra(StoryReplayContract.EXTRA_RECIPE_JSON))
            .takeIf { it.camera == StoryCameraMode.CHASE }

    override fun onStart() {
        super.onStart()
        if (::mapView.isInitialized) mapView.onStart()
    }

    override fun onResume() {
        super.onResume()
        if (::mapView.isInitialized) mapView.onResume()
    }

    override fun onPause() {
        if (::mapView.isInitialized) mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
        if (::mapView.isInitialized) mapView.onStop()
        super.onStop()
        if (!isFinishing && !isChangingConfigurations && exportJob?.isActive == true) {
            exportJob?.cancel()
            finishWithError("O replay 3D precisa do app aberto. Gere novamente quando voltar.")
        }
    }

    override fun onDestroy() {
        if (::mapView.isInitialized) mapView.onDestroy()
        super.onDestroy()
    }
}

/** Intent/result contract between the detail screen and the replay renderer. */
object StoryReplayContract {
    const val EXTRA_ACTIVITY_ID = "storyReplayActivityId"
    const val EXTRA_RECIPE_JSON = "storyReplayRecipe"
    const val EXTRA_PALETTE = "storyReplayPalette"

    const val RESULT_VIDEO_URI = "storyReplayVideoUri"
    const val RESULT_SAVED_TO_GALLERY = "storyReplaySavedToGallery"
    const val RESULT_COVER_URI = "storyReplayCoverUri"
    const val RESULT_POSTER_URI = "storyReplayPosterUri"
    const val RESULT_ERROR = "storyReplayError"
}

@Composable
private fun ReplayOverlay(
    phase: ReplayPhase,
    progress: Float,
    errorMessage: String?,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = McTheme.colors
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "REPLAY 3D",
                style = McTextStyles.overline,
                color = colors.accent,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (phase) {
                    ReplayPhase.PREPARING -> "Preparando o mapa"
                    ReplayPhase.RENDERING -> "Renderizando seu trajeto"
                    ReplayPhase.DONE -> "Pronto"
                    ReplayPhase.ERROR -> "Não deu para gerar"
                },
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (phase) {
                    ReplayPhase.PREPARING -> "Baixando tiles e montando a câmera 3D."
                    ReplayPhase.RENDERING -> "Mantenha o app aberto até o fim."
                    ReplayPhase.DONE -> "O vídeo foi salvo."
                    ReplayPhase.ERROR -> errorMessage ?: "Tente novamente."
                },
                style = McTextStyles.caption,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (phase == ReplayPhase.RENDERING || phase == ReplayPhase.PREPARING) {
                if (phase == ReplayPhase.PREPARING) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.18f),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.18f),
                    )
                    Text(
                        text = "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}%",
                        style = McTextStyles.caption,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.42f),
                ) {
                    McSecondaryButton(
                        text = "Cancelar",
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(2.dp),
                        minHeight = 48.dp,
                    )
                }
            } else if (phase == ReplayPhase.ERROR) {
                McPrimaryButton(
                    text = "Tentar de novo",
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 52.dp,
                )
                McSecondaryButton(
                    text = "Voltar",
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 48.dp,
                )
            }
        }
    }
}
