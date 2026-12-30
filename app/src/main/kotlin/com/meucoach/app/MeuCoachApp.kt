package com.meucoach.app

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.meucoach.app.health.HealthSyncViewModel
import com.meucoach.app.reminder.NotificationNavigation
import com.meucoach.app.ui.activities.ActivitiesScreen
import com.meucoach.app.ui.activitydetail.ActivityDetailScreen
import com.meucoach.app.ui.calibration.CalibrationScreen
import com.meucoach.app.ui.checkin.CheckInScreen
import com.meucoach.app.ui.coach.CoachRoute
import com.meucoach.app.ui.data.DataManagementScreen
import com.meucoach.app.ui.data.coach.CoachOfflineScreen
import com.meucoach.app.ui.guided.GuidedRoute
import com.meucoach.app.ui.guided.guidedStartArgsFromJson
import com.meucoach.app.ui.guided.guidedStartArgsToJson
import com.meucoach.app.ui.importer.ImportedRunPromptHost
import com.meucoach.app.ui.metrics.HealthScreen
import com.meucoach.app.ui.onboarding.OnboardingScreen
import com.meucoach.app.ui.profile.GuideScreen
import com.meucoach.app.ui.profile.ProfileGateViewModel
import com.meucoach.app.ui.profile.ProfileScreen
import com.meucoach.app.ui.today.TodayRoute
import com.meucoach.app.ui.trends.PeriodComparisonScreen
import com.meucoach.app.ui.trends.TrendsScreen
import com.meucoach.app.ui.tutorial.TourSpotlightAnchors
import com.meucoach.app.ui.tutorial.TourSpotlightHost
import com.meucoach.app.ui.tutorial.TourSpotlightStep
import com.meucoach.app.ui.tutorial.TutorialScreen
import com.meucoach.app.ui.tutorial.TutorialViewModel
import com.meucoach.app.ui.tutorial.WelcomeScreen
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McBottomBar
import com.meucoach.core.designsystem.component.McBottomBarItem
import com.meucoach.core.designsystem.theme.McTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

internal sealed class AppDestination(val route: String, val label: String, val icon: ImageVector) {
    data object Today : AppDestination("today", "Hoje", Icons.Outlined.WbSunny)
    data object Activities : AppDestination(
        "activities",
        "Corridas",
        Icons.AutoMirrored.Outlined.DirectionsRun,
    )
    data object Trends : AppDestination("trends", "Tendências", Icons.AutoMirrored.Outlined.ShowChart)
    data object Health : AppDestination("health", "Saúde", Icons.Outlined.MonitorHeart)
    data object Coach : AppDestination("coach", "Coach", Icons.Outlined.AutoAwesome)
    data object Profile : AppDestination("profile", "Perfil", Icons.Outlined.Person)
}

internal val destinations = listOf(
    AppDestination.Today,
    AppDestination.Activities,
    AppDestination.Coach,
    AppDestination.Trends,
    AppDestination.Health,
)

private const val ACTIVITY_DETAIL_ROUTE = "activity/{activityId}"
private const val PROFILE_EDIT_ROUTE = "profile/edit"
private const val PROFILE_EDIT_DAYS_ROUTE = "profile/edit/days"
private const val CALIBRATION_ROUTE = "profile/calibration?activityId={activityId}"
private const val CALIBRATION_BASE_ROUTE = "profile/calibration"
private const val CALIBRATION_ACTIVITY_ARG = "activityId"
private const val DATA_MANAGEMENT_ROUTE = "profile/data"
private const val COACH_OFFLINE_ROUTE = "profile/data/coach"
private const val GUIDE_ROUTE = "profile/guide"
private const val CHECK_IN_ROUTE = "check-in"
private const val TUTORIAL_ROUTE = "tutorial"
private const val PERIOD_COMPARISON_ROUTE = "trends/compare"
private const val GUIDED_ROUTE = "guided"

/** Draft pre-filled (never sent) when Hoje bridges to the Coach Livre (A6). */
private const val TODAY_COACH_DRAFT = "Por que meu treino de hoje foi prescrito assim?"

private fun activityDetailRoute(activityId: String): String = "activity/${Uri.encode(activityId)}"

private fun calibrationRoute(activityId: String? = null): String = if (activityId == null) {
    CALIBRATION_BASE_ROUTE
} else {
    "$CALIBRATION_BASE_ROUTE?$CALIBRATION_ACTIVITY_ARG=${Uri.encode(activityId)}"
}

/**
 * Switches bottom-bar tabs while keeping the other tabs' state.
 *
 * The start destination is never restored: Navigation stores the saved state of the
 * tab that was left under the `popUpTo` destination's id, so restoring "today" after
 * visiting "trends" reopened "trends" instead of going home.
 */
internal fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = route != AppDestination.Today.route
    }
}

@Composable
fun MeuCoachApp(gateViewModel: ProfileGateViewModel = hiltViewModel()) {
    val gate by gateViewModel.uiState.collectAsStateWithLifecycle()
    // A data reset clears welcomeSeen while this gate stays alive and resumed;
    // re-read it on resume (the store listener covers the reset itself).
    LifecycleResumeEffect(Unit) {
        gateViewModel.refreshWelcome()
        onPauseOrDispose { }
    }
    when {
        gate.isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = McTheme.colors.accent,
                    strokeWidth = 2.dp,
                )
            }
        }

        gate.profile == null && !gate.welcomeSeen -> WelcomeScreen(onStart = gateViewModel::markWelcomeSeen)

        gate.profile == null -> OnboardingScreen(onDone = {})

        else -> MainContent()
    }
}

/**
 * ADR 0094: the tutorial route owns the first-run flow. It auto-opens once
 * from Today while unseen; action screens stack on top of the route and
 * return to the saved scene. `seen` is shared through the outer ViewModel so
 * finishing/skipping in the route updates this gate without a loop.
 */
internal fun shouldAutoOpenFirstRunTour(seen: Boolean, currentRoute: String): Boolean =
    !seen && currentRoute == AppDestination.Today.route

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainContent() {
    val tutorialViewModel: TutorialViewModel = hiltViewModel()
    val tutorialState by tutorialViewModel.uiState.collectAsStateWithLifecycle()
    val tourAnchors = remember { TourSpotlightAnchors() }
    val healthSyncViewModel: HealthSyncViewModel = hiltViewModel()
    val navController = rememberNavController()
    // One-shot draft for the Coach Livre composer, set only by the Hoje bridge
    // link (A6); cleared as soon as the composer consumes it. Never sent here.
    var coachDraft by rememberSaveable { mutableStateOf<String?>(null) }
    // One-shot guided start args (ADR 0100), same saveable-String pattern as
    // the Coach draft above: the step list does not fit plain route arguments.
    var guidedArgsJson by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        healthSyncViewModel.syncOnResume()
        onPauseOrDispose { }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.Today.route
    // Esconde a bottom bar com o teclado aberto: sem isso o input do Coach
    // flutua acima do teclado (altura da bar + teclado) em vez de colar nele.
    val imeVisible = WindowInsets.isImeVisible
    val showBottomBar = currentRoute != ACTIVITY_DETAIL_ROUTE &&
        currentRoute != PROFILE_EDIT_ROUTE &&
        currentRoute != PROFILE_EDIT_DAYS_ROUTE &&
        currentRoute != CALIBRATION_ROUTE &&
        currentRoute != DATA_MANAGEMENT_ROUTE &&
        currentRoute != COACH_OFFLINE_ROUTE &&
        currentRoute != CHECK_IN_ROUTE &&
        currentRoute != TUTORIAL_ROUTE &&
        currentRoute != PERIOD_COMPARISON_ROUTE &&
        currentRoute != GUIDED_ROUTE &&
        currentRoute != AppDestination.Profile.route &&
        !imeVisible
    val showGear = showBottomBar &&
        currentRoute != AppDestination.Today.route &&
        currentRoute != AppDestination.Coach.route
    val context = LocalContext.current
    val showDemoMessage: (String) -> Unit = { message ->
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(tutorialState.seen, currentRoute) {
        if (shouldAutoOpenFirstRunTour(tutorialState.seen, currentRoute)) {
            navController.navigate(TUTORIAL_ROUTE) { launchSingleTop = true }
        }
    }
    val requestedRoute by NotificationNavigation.route.collectAsStateWithLifecycle()
    LaunchedEffect(requestedRoute) {
        val route = requestedRoute ?: return@LaunchedEffect
        navController.navigate(route) { launchSingleTop = true }
        NotificationNavigation.consume()
    }

    val hazeState = rememberHazeState()
    val density = LocalDensity.current
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val bottomBarClearance = if (showBottomBar) {
        with(density) { bottomBarHeightPx.toDp() }
    } else {
        0.dp
    }

    CompositionLocalProvider(LocalBottomBarClearance provides bottomBarClearance) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (showBottomBar) Modifier.hazeSource(hazeState) else Modifier),
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = McTheme.colors.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.Today.route,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        composable(AppDestination.Today.route) {
                            TodayRoute(
                                onMissingProfile = showDemoMessage,
                                onCheckInClick = { navController.navigate(CHECK_IN_ROUTE) },
                                onTrendsClick = {
                                    navController.navigateToTab(AppDestination.Trends.route)
                                },
                                onActivityClick = { activityId ->
                                    navController.navigate(activityDetailRoute(activityId))
                                },
                                onProfileClick = {
                                    navController.navigateToTab(AppDestination.Profile.route)
                                },
                                onImportClick = {
                                    navController.navigateToTab(AppDestination.Activities.route)
                                },
                                onHealthClick = {
                                    navController.navigateToTab(AppDestination.Health.route)
                                },
                                onOpenCoach = {
                                    coachDraft = TODAY_COACH_DRAFT
                                    navController.navigateToTab(AppDestination.Coach.route)
                                },
                                onStartGuided = { args ->
                                    guidedArgsJson = guidedStartArgsToJson(args)
                                    navController.navigate(GUIDED_ROUTE) { launchSingleTop = true }
                                },
                                onOpenProfileDayPreferences = {
                                    navController.navigate(PROFILE_EDIT_DAYS_ROUTE)
                                },
                                tourAnchors = tourAnchors,
                            )
                        }
                        composable(CHECK_IN_ROUTE) {
                            CheckInScreen(
                                onBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() },
                            )
                        }
                        composable(GUIDED_ROUTE) {
                            GuidedRoute(
                                args = guidedArgsJson?.let(::guidedStartArgsFromJson),
                                onFinished = {
                                    navController.popBackStack(
                                        AppDestination.Today.route,
                                        inclusive = false,
                                    )
                                },
                            )
                        }
                        composable(AppDestination.Activities.route) {
                            ActivitiesScreen(
                                onActivityClick = { activityId ->
                                    navController.navigate(activityDetailRoute(activityId))
                                },
                                onOpenData = { navController.navigate(DATA_MANAGEMENT_ROUTE) },
                                onComparePeriods = { navController.navigate(PERIOD_COMPARISON_ROUTE) },
                            )
                        }
                        composable(ACTIVITY_DETAIL_ROUTE) {
                            ActivityDetailScreen(
                                onBack = { navController.popBackStack() },
                                onCalibrate = { activityId ->
                                    navController.navigate(calibrationRoute(activityId))
                                },
                            )
                        }
                        composable(AppDestination.Trends.route) {
                            TrendsScreen(
                                onCheckInClick = { navController.navigate(CHECK_IN_ROUTE) },
                                onImportClick = {
                                    navController.navigateToTab(AppDestination.Activities.route)
                                },
                                onComparePeriodsClick = { navController.navigate(PERIOD_COMPARISON_ROUTE) },
                            )
                        }
                        composable(PERIOD_COMPARISON_ROUTE) {
                            PeriodComparisonScreen(onBack = { navController.popBackStack() })
                        }
                        composable(AppDestination.Coach.route) {
                            CoachRoute(
                                initialDraft = coachDraft,
                                onInitialDraftConsumed = { coachDraft = null },
                                onTodayClick = { navController.navigateToTab(AppDestination.Today.route) },
                                onTrendsClick = { navController.navigateToTab(AppDestination.Trends.route) },
                                onActivityClick = { activityId ->
                                    navController.navigate(activityDetailRoute(activityId))
                                },
                                onSettingsClick = {
                                    navController.navigate(AppDestination.Profile.route)
                                },
                            )
                        }
                        composable(AppDestination.Profile.route) {
                            ProfileScreen(
                                onEdit = { navController.navigate(PROFILE_EDIT_ROUTE) },
                                onCalibrate = { navController.navigate(calibrationRoute()) },
                                onOpenHealth = { navController.navigateToTab(AppDestination.Health.route) },
                                onManageData = { navController.navigate(DATA_MANAGEMENT_ROUTE) },
                                onShowTutorial = { navController.navigate(TUTORIAL_ROUTE) },
                                onShowChecklist = { navController.navigateToTab(AppDestination.Today.route) },
                                onShowGuide = { navController.navigate(GUIDE_ROUTE) },
                            )
                        }
                        composable(AppDestination.Health.route) {
                            HealthScreen()
                        }
                        composable(DATA_MANAGEMENT_ROUTE) {
                            DataManagementScreen(
                                onBack = { navController.popBackStack() },
                                onEditProfile = { navController.navigate(PROFILE_EDIT_ROUTE) },
                                onOpenGuide = { navController.navigate(GUIDE_ROUTE) },
                                onOpenCoachOffline = { navController.navigate(COACH_OFFLINE_ROUTE) },
                            )
                        }
                        composable(COACH_OFFLINE_ROUTE) {
                            CoachOfflineScreen(onBack = { navController.popBackStack() })
                        }
                        composable(GUIDE_ROUTE) {
                            GuideScreen(
                                onBack = { navController.popBackStack() },
                                onOpenToday = { navController.navigateToTab(AppDestination.Today.route) },
                                onOpenCoach = { navController.navigateToTab(AppDestination.Coach.route) },
                                onOpenActivities = { navController.navigateToTab(AppDestination.Activities.route) },
                                onOpenHealth = { navController.navigateToTab(AppDestination.Health.route) },
                                onOpenTrends = { navController.navigateToTab(AppDestination.Trends.route) },
                                onOpenProfile = {
                                    navController.navigateToTab(AppDestination.Profile.route)
                                },
                                onCalibrate = { navController.navigate(calibrationRoute()) },
                                onManageData = { navController.navigate(DATA_MANAGEMENT_ROUTE) },
                            )
                        }
                        composable(TUTORIAL_ROUTE) {
                            TutorialScreen(
                                onDone = { navController.popBackStack() },
                                onCheckIn = { navController.navigate(CHECK_IN_ROUTE) },
                                onImport = { navController.navigateToTab(AppDestination.Activities.route) },
                                onHealth = { navController.navigateToTab(AppDestination.Health.route) },
                                onOpenProfile = { navController.navigateToTab(AppDestination.Profile.route) },
                                viewModel = tutorialViewModel,
                            )
                        }
                        composable(PROFILE_EDIT_ROUTE) {
                            OnboardingScreen(
                                onDone = { navController.popBackStack() },
                                onCancel = { navController.popBackStack() },
                            )
                        }
                        composable(PROFILE_EDIT_DAYS_ROUTE) {
                            OnboardingScreen(
                                onDone = { navController.popBackStack() },
                                onCancel = { navController.popBackStack() },
                                initialStep = 1,
                            )
                        }
                        composable(
                            route = CALIBRATION_ROUTE,
                            arguments = listOf(
                                navArgument(CALIBRATION_ACTIVITY_ARG) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) {
                            CalibrationScreen(
                                onBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { bottomBarHeightPx = it.height },
                ) {
                    McBottomBar(
                        items = destinations.map { destination ->
                            McBottomBarItem(
                                route = destination.route,
                                label = destination.label,
                                icon = destination.icon,
                            )
                        },
                        selectedRoute = currentRoute,
                        onSelect = { route ->
                            navController.navigateToTab(route)
                        },
                        hazeState = hazeState,
                        modifier = Modifier
                            .onGloballyPositioned { tourAnchors.set(TourSpotlightStep.TABS, it) }
                            .testTag("tour-anchor-tabs"),
                    )
                }
            }
            if (showGear) {
                IconButton(
                    onClick = { navController.navigate(AppDestination.Profile.route) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 8.dp)
                        .background(
                            color = McTheme.colors.background.copy(alpha = 0.94f),
                            shape = CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Abrir perfil",
                        modifier = Modifier.size(24.dp),
                        tint = McTheme.colors.textSecondary,
                    )
                }
            }
            ImportedRunPromptHost()
            // Guided stops live at the root so S4 can ring the real bottom bar;
            // they only ever show over the settled Hoje (ADR 0094 §2.5).
            if (currentRoute == AppDestination.Today.route) {
                TourSpotlightHost(
                    uiState = tutorialState,
                    anchors = tourAnchors,
                    onAdvance = { tutorialViewModel.advanceSpotlight() },
                    onSkipAll = tutorialViewModel::skipSpotlights,
                    onAnchorMissing = { tutorialViewModel.advanceSpotlight(it) },
                )
            }
        }
    }
}
