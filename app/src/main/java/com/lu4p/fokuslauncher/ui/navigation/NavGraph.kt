package com.lu4p.fokuslauncher.ui.navigation

import android.app.Activity
import android.app.ActivityOptions
import com.lu4p.fokuslauncher.MainActivity
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.activity.compose.LocalActivity
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedContentScope
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.ui.util.FokusMotion
import com.lu4p.fokuslauncher.ui.util.LocalSystemAnimationsEnabled
import com.lu4p.fokuslauncher.ui.util.OnResumeEffect
import com.lu4p.fokuslauncher.ui.util.rememberSystemAnimationsEnabled
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.view.WindowManager
import com.lu4p.fokuslauncher.data.model.HomeShortcut
import com.lu4p.fokuslauncher.data.model.ShortcutTarget
import com.lu4p.fokuslauncher.data.local.TwoFingerDirection
import com.lu4p.fokuslauncher.ui.drawer.AppDrawerScreen
import com.lu4p.fokuslauncher.ui.drawer.AppDrawerViewModel
import com.lu4p.fokuslauncher.ui.home.HomeScreen
import com.lu4p.fokuslauncher.ui.home.HomeViewModel
import com.lu4p.fokuslauncher.ui.home.detectTwoFingerSwipes
import com.lu4p.fokuslauncher.ui.onboarding.OnboardingScreen
import com.lu4p.fokuslauncher.ui.settings.AppearanceSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.GesturesSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.AppsManagementSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.EditHomeAppsScreen
import com.lu4p.fokuslauncher.ui.settings.EditShortcutsScreen
import com.lu4p.fokuslauncher.ui.settings.DeviceControlSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.DrawerBehaviorSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.HomeWidgetsSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.PomodoroSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.IconPickerScreen
import com.lu4p.fokuslauncher.ui.settings.ProfileNamesSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.SettingsScreen
import com.lu4p.fokuslauncher.ui.settings.SettingsViewModel
import com.lu4p.fokuslauncher.ui.settings.GlobalSearchSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.DailyDigestSettingsScreen
import com.lu4p.fokuslauncher.ui.settings.RssSettingsScreen
import com.lu4p.fokuslauncher.ui.rss.RssFeedScreen
import com.lu4p.fokuslauncher.ui.search.GlobalSearchScreen
import androidx.compose.ui.res.stringResource
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.ui.theme.FokusBackdrop
import com.lu4p.fokuslauncher.ui.widgets.WidgetPageScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.util.function.Consumer

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val SETTINGS_GESTURES = "settings_gestures"
    const val SETTINGS_DEVICE_CONTROL = "settings_device_control"
    const val SETTINGS_EDIT_HOME_APPS = "settings_edit_home_apps"
    const val SETTINGS_EDIT_SHORTCUTS = "settings_edit_shortcuts"
    const val SETTINGS_ICON_PICKER_SHORTCUT = "settings_icon_picker/shortcut/{index}"
    const val SETTINGS_HOME_WIDGETS = "settings_home_widgets"
    const val SETTINGS_POMODORO = "settings_pomodoro"
    const val SETTINGS_PROFILE_NAMES = "settings_profile_names"
    const val SETTINGS_APPEARANCE = "settings_appearance"
    const val SETTINGS_DRAWER_BEHAVIOR = "settings_drawer_behavior"
    const val SETTINGS_APPS_MANAGEMENT = "settings_apps_management"
    const val SETTINGS_GLOBAL_SEARCH = "settings_global_search"
    const val SETTINGS_RSS = "settings_rss"
    const val SETTINGS_DAILY_DIGEST = "settings_daily_digest"

    fun iconPickerShortcut(index: Int): String = "settings_icon_picker/shortcut/$index"
}

private const val SWIPE_THRESHOLD = 54f
private const val ANIM_DURATION = 140
/** Hold at full slide after triggering a shortcut launch, then snap home (ms). */
private const val SWIPE_LAUNCH_HOLD_MS = 20L
private const val HORIZONTAL_MAX_SLIDE_RATIO = 0.6f
private const val HORIZONTAL_TRIGGER_RATIO = 0.22f
private const val HORIZONTAL_DRAG_GAIN = 2.0f

private enum class SwipeSide { LEFT, RIGHT }

private enum class SidePageKind { WIDGET_PAGE, RSS_FEED }

private data class SidePageSlot(val side: SwipeSide, val kind: SidePageKind)

private fun ShortcutTarget?.toSidePageKind(): SidePageKind? = when (this) {
    is ShortcutTarget.WidgetPage -> SidePageKind.WIDGET_PAGE
    is ShortcutTarget.RssFeed -> SidePageKind.RSS_FEED
    else -> null
}

private fun snapBackAnimationSpec() = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessHigh
)

/** Drawer fade spec for ultra-snappy Lawnchair-style transitions. */
private fun <T> drawerFadeSpec() = tween<T>(115, easing = FokusMotion.LawnchairDecelerate)

private val DrawerOverlayScrimColor = Color.Black.copy(alpha = 0.90f)

/** Animates [from] → [to], or snaps instantly when system animations are disabled. */
private suspend fun animateHorizontalOffset(
    from: Float,
    to: Float,
    animationsEnabled: Boolean,
    onValue: (Float) -> Unit,
) {
    if (!animationsEnabled || from == to) {
        onValue(to)
        return
    }
    Animatable(from).animateTo(
        targetValue = to,
        animationSpec = snapBackAnimationSpec(),
    ) {
        onValue(value)
    }
}

@Composable
private fun settingsViewModel(activity: ComponentActivity): SettingsViewModel =
        hiltViewModel(viewModelStoreOwner = activity)

private fun NavGraphBuilder.fokusSettingsComposable(
        route: String,
        arguments: List<NamedNavArgument> = emptyList(),
        deepLinks: List<NavDeepLink> = emptyList(),
        content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(
            route = route,
            arguments = arguments,
            deepLinks = deepLinks,
            enterTransition = {
                slideInHorizontally(
                    tween(FokusMotion.SETTINGS_SLIDE_DURATION_MS, easing = FokusMotion.LawnchairDecelerate)
                ) { it / 7 } + fadeIn(tween(120, easing = FokusMotion.LawnchairDecelerate))
            },
            exitTransition = {
                slideOutHorizontally(
                    tween(120, easing = FokusMotion.EmphasizedAccelerate)
                ) { -it / 10 } + fadeOut(tween(100))
            },
            popEnterTransition = {
                slideInHorizontally(
                    tween(FokusMotion.SETTINGS_SLIDE_DURATION_MS, easing = FokusMotion.LawnchairDecelerate)
                ) { -it / 10 } + fadeIn(tween(120, easing = FokusMotion.LawnchairDecelerate))
            },
            popExitTransition = {
                slideOutHorizontally(
                    tween(120, easing = FokusMotion.EmphasizedAccelerate)
                ) { it / 7 } + fadeOut(tween(100))
            },
            content = content,
    )
}

@Composable
fun FokusNavGraph(
    navGraphViewModel: FokusNavGraphViewModel = hiltViewModel()
) {
    val hasCompletedOnboarding by navGraphViewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()

    if (!hasCompletedOnboarding) {
        OnboardingScreen(
            onNavigateToHome = { /* ViewModel sets hasCompletedOnboarding */ }
        )
        return
    }

    val navController = rememberNavController()
    var showDrawer by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showRssFeed by remember { mutableStateOf(false) }
    var activeSidePage by remember { mutableStateOf<SidePageSlot?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val keyboardControllerUpdated = rememberUpdatedState(keyboardController)
    val systemAnimationsEnabled = rememberSystemAnimationsEnabled()

    val componentActivity = LocalActivity.current as ComponentActivity
    val launcherHomeCoordinator =
        hiltViewModel<LauncherHomeCoordinatorViewModel>(viewModelStoreOwner = componentActivity)

    LaunchedEffect(launcherHomeCoordinator, navController) {
        launcherHomeCoordinator.goHomeRequests.collect {
            // Hide IME with the drawer exit; goHome bypasses AppDrawer close helpers.
            keyboardControllerUpdated.value?.hide()
            showDrawer = false
            showGlobalSearch = false
            showRssFeed = false
            activeSidePage = null
            navController.popBackStack(Routes.HOME, inclusive = false)
        }
    }

    val pendingOpenGlobalSearch by launcherHomeCoordinator.pendingOpenGlobalSearch.collectAsStateWithLifecycle()
    LaunchedEffect(pendingOpenGlobalSearch, navController) {
        if (pendingOpenGlobalSearch) {
            launcherHomeCoordinator.consumeOpenGlobalSearch()
            keyboardControllerUpdated.value?.hide()
            showDrawer = false
            showRssFeed = false
            activeSidePage = null
            navController.popBackStack(Routes.HOME, inclusive = false)
            showGlobalSearch = true
        }
    }

    val activity = LocalActivity.current
    // Keep window-level blur/dim cleared: Settings routes use opaque Color.Black and overlays draw
    // their own lightweight Compose scrims, so cross-window blur only wastes compositor frames.
    LaunchedEffect(activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity?.window?.let { window ->
                window.setBackgroundBlurRadius(0)
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.attributes.blurBehindRadius = 0
                window.setDimAmount(0f)
                window.attributes = window.attributes
            }
        }
    }

    CompositionLocalProvider(LocalSystemAnimationsEnabled provides systemAnimationsEnabled) {
    Box(Modifier.fillMaxSize()) {
        Box(
                modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent)
        ) {
            // ── Main navigation (Home + Settings) ──────────────────────
            NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            enterTransition = { fadeIn(tween(ANIM_DURATION)) },
            exitTransition = { fadeOut(tween(ANIM_DURATION)) }
        ) {
            // =====================  HOME  =====================
            composable(
                Routes.HOME,
                exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
                popEnterTransition = { EnterTransition.None }
            ) {
                BackHandler(enabled = true) { /* launcher: no-op */ }

                // Eager scope: start loading apps and pre-warming drawer caches as soon as Home is
                // shown, not on first drawer composition (faster first open).
                val appDrawerViewModel: AppDrawerViewModel = hiltViewModel()

                val homeViewModel: HomeViewModel = hiltViewModel()
                val lifecycleOwner = LocalLifecycleOwner.current

                // Home / middle nav button: dismiss empty-space long-press menu (and app menu).
                LaunchedEffect(launcherHomeCoordinator, homeViewModel) {
                    launcherHomeCoordinator.goHomeRequests.collect {
                        homeViewModel.dismissHomeOverlays()
                    }
                }

                val swipeLeftTarget by homeViewModel.swipeLeftTarget.collectAsStateWithLifecycle()
                val swipeRightTarget by homeViewModel.swipeRightTarget.collectAsStateWithLifecycle()
                val swipeDownTarget by homeViewModel.swipeDownTarget.collectAsStateWithLifecycle()
                val twoFingerTargets = TwoFingerDirection.entries.associateWith { direction ->
                    val target by homeViewModel.twoFingerTargets.getValue(direction).collectAsStateWithLifecycle()
                    target
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    val density = LocalDensity.current
                    val pageWidthPx = with(density) { maxWidth.toPx() }
                    val maxSlidePx = with(density) { (maxWidth * HORIZONTAL_MAX_SLIDE_RATIO).toPx() }
                    val triggerPx = with(density) { (maxWidth * HORIZONTAL_TRIGGER_RATIO).toPx() }
                    var horizontalOffsetPx by remember { mutableFloatStateOf(0f) }
                    var draggingSidePage by remember { mutableStateOf<SidePageSlot?>(null) }
                    val coroutineScope = rememberCoroutineScope()
                    var launchTriggered by remember { mutableStateOf(false) }
                    var twoFingersActive by remember { mutableStateOf(false) }
                    var ignoreVerticalDrag by remember { mutableStateOf(false) }
                    var ignoreHorizontalDrag by remember { mutableStateOf(false) }
                    // With animations off, only show settled positions (no finger-follow slide).
                    val displayedHorizontalOffsetPx =
                        when {
                            systemAnimationsEnabled -> horizontalOffsetPx
                            activeSidePage?.side == SwipeSide.RIGHT -> pageWidthPx
                            activeSidePage?.side == SwipeSide.LEFT -> -pageWidthPx
                            else -> 0f
                        }

                    // Track the current snap-back job so we can cancel it on resume
                    var snapBackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

                    // Reset horizontal offset when returning from launched app
                    OnResumeEffect(lifecycleOwner, coroutineScope) {
                        snapBackJob?.cancel()
                        horizontalOffsetPx = 0f
                        activeSidePage = null
                        draggingSidePage = null
                        launchTriggered = false
                    }

                    LaunchedEffect(launchTriggered, systemAnimationsEnabled) {
                        if (launchTriggered) {
                            if (!systemAnimationsEnabled) {
                                horizontalOffsetPx = 0f
                                return@LaunchedEffect
                            }
                            // Launch in a separate job we can track and cancel
                            snapBackJob = coroutineScope.launch {
                                // Keep the panel at the swiped position briefly so launch feels continuous.
                                delay(SWIPE_LAUNCH_HOLD_MS)
                                animateHorizontalOffset(
                                    from = horizontalOffsetPx,
                                    to = 0f,
                                    animationsEnabled = true,
                                ) {
                                    horizontalOffsetPx = it
                                }
                                launchTriggered = false
                                snapBackJob = null
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .detectTwoFingerSwipes(
                                onTwoFingersActive = { active ->
                                    twoFingersActive = active
                                    if (active) {
                                        ignoreVerticalDrag = true
                                        ignoreHorizontalDrag = true
                                    }
                                    if (active && activeSidePage == null) {
                                        horizontalOffsetPx = 0f
                                        draggingSidePage = null
                                    }
                                },
                                onSwipe = { direction ->
                                    if (activeSidePage == null && draggingSidePage == null && !showDrawer) {
                                        twoFingerTargets[direction]?.let { target ->
                                            val sideKind = target.toSidePageKind()
                                            if (sideKind == SidePageKind.WIDGET_PAGE ||
                                                (sideKind == SidePageKind.RSS_FEED &&
                                                    (direction == TwoFingerDirection.LEFT || direction == TwoFingerDirection.RIGHT))
                                            ) {
                                                val side = if (direction == TwoFingerDirection.LEFT)
                                                    SwipeSide.LEFT else SwipeSide.RIGHT
                                                activeSidePage = SidePageSlot(side, sideKind)
                                                horizontalOffsetPx = if (side == SwipeSide.LEFT)
                                                    -pageWidthPx else pageWidthPx
                                            } else if (target is ShortcutTarget.RssFeed) {
                                                showRssFeed = true
                                            } else if (target is ShortcutTarget.GlobalSearch) {
                                                showGlobalSearch = true
                                            } else if (target is ShortcutTarget.LauncherSettings) {
                                                navController.navigateSingleTop(Routes.SETTINGS)
                                            } else if (target is ShortcutTarget.QuickSettings) {
                                                activity?.let(MainActivity::expandQuickSettings)
                                            } else if (target is ShortcutTarget.UnlockPrivateSpace) {
                                                homeViewModel.launchShortcut(HomeShortcut(target = target))
                                            } else {
                                                activity?.launchWithBottomReveal(target)
                                            }
                                        }
                                    }
                                },
                            )
                            .pointerInput(activeSidePage, draggingSidePage, swipeDownTarget, pageWidthPx) {
                                var verticalDragOffset = 0f
                                var drawerTriggered = false
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        verticalDragOffset = 0f
                                        drawerTriggered = false
                                        ignoreVerticalDrag = twoFingersActive
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        if (ignoreVerticalDrag || twoFingersActive) return@detectVerticalDragGestures
                                        if (activeSidePage != null || draggingSidePage != null) {
                                            return@detectVerticalDragGestures
                                        }
                                        change.consume()
                                        verticalDragOffset += dragAmount
                                        if (!drawerTriggered && verticalDragOffset < -SWIPE_THRESHOLD) {
                                            drawerTriggered = true
                                            verticalDragOffset = 0f
                                            showDrawer = true
                                        }
                                    },
                                    onDragEnd = {
                                        if (ignoreVerticalDrag || twoFingersActive) {
                                            verticalDragOffset = 0f
                                            return@detectVerticalDragGestures
                                        }
                                        when {
                                            verticalDragOffset > SWIPE_THRESHOLD -> {
                                                swipeDownTarget?.let { target ->
                                                    when (target) {
                                                        is ShortcutTarget.GlobalSearch ->
                                                            showGlobalSearch = true
                                                        is ShortcutTarget.RssFeed ->
                                                            showRssFeed = true
                                                        is ShortcutTarget.WidgetPage -> {
                                                            activeSidePage = SidePageSlot(SwipeSide.RIGHT, SidePageKind.WIDGET_PAGE)
                                                            horizontalOffsetPx = pageWidthPx
                                                        }
                                                        is ShortcutTarget.LauncherSettings ->
                                                            navController.navigateSingleTop(Routes.SETTINGS)
                                                        is ShortcutTarget.QuickSettings ->
                                                            activity?.let(MainActivity::expandQuickSettings)
                                                        is ShortcutTarget.UnlockPrivateSpace ->
                                                            homeViewModel.launchShortcut(HomeShortcut(target = target))
                                                        else ->
                                                            activity?.launchWithBottomReveal(target)
                                                    }
                                                }
                                            }
                                        }
                                        verticalDragOffset = 0f
                                        drawerTriggered = false
                                    },
                                    onDragCancel = {
                                        verticalDragOffset = 0f
                                        drawerTriggered = false
                                    }
                                )
                            }
                            .then(
                                        if (swipeLeftTarget != null || swipeRightTarget != null) {
                                            val minSlidePx =
                                                if (swipeLeftTarget != null) {
                                                    if (swipeLeftTarget.toSidePageKind() != null) -pageWidthPx
                                                    else -maxSlidePx
                                                } else 0f
                                            val maxSlidePxVal =
                                                if (swipeRightTarget != null) {
                                                    if (swipeRightTarget.toSidePageKind() != null) pageWidthPx
                                                    else maxSlidePx
                                                } else 0f
                                            Modifier.pointerInput(
                                                swipeLeftTarget,
                                                swipeRightTarget,
                                                pageWidthPx,
                                                maxSlidePx,
                                                triggerPx,
                                                minSlidePx,
                                                maxSlidePxVal,
                                                systemAnimationsEnabled,
                                            ) {
                                                val settleHorizontalDrag: () -> Unit = {
                                                    if (!launchTriggered) {
                                                        coroutineScope.launch {
                                                            val slot = draggingSidePage
                                                            if (slot != null && abs(horizontalOffsetPx) >= triggerPx) {
                                                                val targetValue =
                                                                    if (slot.side == SwipeSide.RIGHT) pageWidthPx
                                                                    else -pageWidthPx
                                                                animateHorizontalOffset(
                                                                        from = horizontalOffsetPx,
                                                                        to = targetValue,
                                                                        animationsEnabled = systemAnimationsEnabled,
                                                                ) {
                                                                    horizontalOffsetPx = it
                                                                }
                                                                activeSidePage = slot
                                                            } else {
                                                                animateHorizontalOffset(
                                                                        from = horizontalOffsetPx,
                                                                        to = 0f,
                                                                        animationsEnabled = systemAnimationsEnabled,
                                                                ) {
                                                                    horizontalOffsetPx = it
                                                                }
                                                            }
                                                            draggingSidePage = null
                                                        }
                                                    }
                                                }
                                                detectHorizontalDragGestures(
                                                    onDragStart = {
                                                        ignoreHorizontalDrag = twoFingersActive
                                                        if (activeSidePage != null) return@detectHorizontalDragGestures
                                                        launchTriggered = false
                                                        draggingSidePage = null
                                                    },
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        if (ignoreHorizontalDrag || twoFingersActive) return@detectHorizontalDragGestures
                                                        if (activeSidePage != null) return@detectHorizontalDragGestures
                                                        if (launchTriggered) return@detectHorizontalDragGestures
                                                        if (horizontalOffsetPx == 0f) {
                                                            if (dragAmount > 0 && swipeRightTarget == null) return@detectHorizontalDragGestures
                                                            if (dragAmount < 0 && swipeLeftTarget == null) return@detectHorizontalDragGestures
                                                        }
                                                        change.consume()
                                                        horizontalOffsetPx =
                                                            (horizontalOffsetPx + (dragAmount * HORIZONTAL_DRAG_GAIN))
                                                                .coerceIn(minSlidePx, maxSlidePxVal)
                                                        val target = if (horizontalOffsetPx > 0f) swipeRightTarget else swipeLeftTarget
                                                        val sideKind = target.toSidePageKind()
                                                        if (sideKind != null) {
                                                            val side =
                                                                if (horizontalOffsetPx > 0f) SwipeSide.RIGHT
                                                                else SwipeSide.LEFT
                                                            draggingSidePage = SidePageSlot(side, sideKind)
                                                        } else if (abs(horizontalOffsetPx) >= triggerPx) {
                                                            if (target != null) {
                                                                launchTriggered = true
                                                                horizontalOffsetPx =
                                                                    if (systemAnimationsEnabled) {
                                                                        if (horizontalOffsetPx > 0f) maxSlidePx else -maxSlidePx
                                                                    } else {
                                                                        0f
                                                                    }
                                                                if (target is ShortcutTarget.GlobalSearch) {
                                                                    launchTriggered = false
                                                                    horizontalOffsetPx = 0f
                                                                    showGlobalSearch = true
                                                                } else if (target is ShortcutTarget.LauncherSettings) {
                                                                    launchTriggered = false
                                                                    horizontalOffsetPx = 0f
                                                                    navController.navigateSingleTop(Routes.SETTINGS)
                                                                } else if (target is ShortcutTarget.QuickSettings) {
                                                                    launchTriggered = false
                                                                    horizontalOffsetPx = 0f
                                                                    activity?.let(MainActivity::expandQuickSettings)
                                                                } else if (target is ShortcutTarget.UnlockPrivateSpace) {
                                                                    homeViewModel.launchShortcut(HomeShortcut(target = target))
                                                                } else {
                                                                    activity?.launchWithBottomReveal(target)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = { if (!ignoreHorizontalDrag && !twoFingersActive) settleHorizontalDrag() },
                                                    onDragCancel = { if (!ignoreHorizontalDrag) settleHorizontalDrag() }
                                                )
                                            }
                                        } else Modifier
                                    )
                            
                    ) {
                        // Preview the side page (Widget Page or RSS Feed) while dragging or once settled open.
                        val previewSlot = activeSidePage ?: draggingSidePage
                        if (previewSlot != null &&
                                        (activeSidePage != null || systemAnimationsEnabled)
                        ) {
                            val closeSidePage: () -> Unit = {
                                coroutineScope.launch {
                                    animateHorizontalOffset(
                                        from = horizontalOffsetPx,
                                        to = 0f,
                                        animationsEnabled = systemAnimationsEnabled,
                                    ) {
                                        horizontalOffsetPx = it
                                    }
                                    activeSidePage = null
                                    draggingSidePage = null
                                }
                            }
                            val sidePageCloseModifier = Modifier
                                .fillMaxSize()
                                .pointerInput(
                                    activeSidePage,
                                    systemAnimationsEnabled,
                                    pageWidthPx,
                                    triggerPx,
                                ) {
                                    fun settleSidePageClose() {
                                        val currentSlot = activeSidePage ?: return
                                        val openOffset =
                                            if (currentSlot.side == SwipeSide.RIGHT) {
                                                pageWidthPx
                                            } else {
                                                -pageWidthPx
                                            }
                                        // Same travel as opening: drag ~triggerPx toward home.
                                        val shouldClose =
                                            abs(openOffset - horizontalOffsetPx) >= triggerPx
                                        coroutineScope.launch {
                                            val targetValue =
                                                when {
                                                    shouldClose -> 0f
                                                    else -> openOffset
                                                }
                                            animateHorizontalOffset(
                                                from = horizontalOffsetPx,
                                                to = targetValue,
                                                animationsEnabled = systemAnimationsEnabled,
                                            ) {
                                                horizontalOffsetPx = it
                                            }
                                            if (shouldClose) {
                                                activeSidePage = null
                                                draggingSidePage = null
                                            }
                                        }
                                    }
                                    detectHorizontalDragGestures(
                                        onDragStart = { },
                                        onHorizontalDrag = { change, dragAmount ->
                                            val currentSlot = activeSidePage
                                                ?: return@detectHorizontalDragGestures
                                            val closes =
                                                (currentSlot.side == SwipeSide.RIGHT && dragAmount < 0f) ||
                                                        (currentSlot.side == SwipeSide.LEFT && dragAmount > 0f)
                                            if (!closes) return@detectHorizontalDragGestures
                                            change.consume()
                                            val next =
                                                horizontalOffsetPx +
                                                    (dragAmount * HORIZONTAL_DRAG_GAIN)
                                            horizontalOffsetPx =
                                                when (currentSlot.side) {
                                                    SwipeSide.RIGHT ->
                                                        next.coerceIn(0f, pageWidthPx)
                                                    SwipeSide.LEFT ->
                                                        next.coerceIn(-pageWidthPx, 0f)
                                                }
                                        },
                                        onDragEnd = { settleSidePageClose() },
                                        onDragCancel = { settleSidePageClose() },
                                    )
                                }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX =
                                            when (previewSlot.side) {
                                                SwipeSide.RIGHT -> displayedHorizontalOffsetPx - pageWidthPx
                                                SwipeSide.LEFT -> displayedHorizontalOffsetPx + pageWidthPx
                                            }
                                    }
                            ) {
                                when (previewSlot.kind) {
                                    SidePageKind.WIDGET_PAGE ->
                                        WidgetPageScreen(
                                            onClose = closeSidePage,
                                            modifier = sidePageCloseModifier,
                                        )
                                    SidePageKind.RSS_FEED ->
                                        RssFeedScreen(
                                            isActive = activeSidePage?.kind == SidePageKind.RSS_FEED,
                                            onClose = closeSidePage,
                                            onOpenSettings = {
                                                activeSidePage = null
                                                draggingSidePage = null
                                                horizontalOffsetPx = 0f
                                                navController.navigateSingleTop(Routes.SETTINGS_RSS)
                                            },
                                            onOpenDigestSettings = {
                                                activeSidePage = null
                                                draggingSidePage = null
                                                horizontalOffsetPx = 0f
                                                navController.navigateSingleTop(Routes.SETTINGS_DAILY_DIGEST)
                                            },
                                            modifier = sidePageCloseModifier,
                                        )
                                }
                            }
                        }
                        val homeOverlayActive =
                            showDrawer || showGlobalSearch || showRssFeed || activeSidePage != null
                        val homeScale by animateFloatAsState(
                            targetValue = if (homeOverlayActive) 0.97f else 1f,
                            animationSpec =
                                if (systemAnimationsEnabled) {
                                    tween(
                                        durationMillis =
                                            if (homeOverlayActive) FokusMotion.DRAWER_ENTER_DURATION_MS
                                            else FokusMotion.DRAWER_EXIT_DURATION_MS,
                                        easing =
                                            if (homeOverlayActive) FokusMotion.LawnchairDecelerate
                                            else FokusMotion.EmphasizedAccelerate,
                                    )
                                } else snap(),
                            label = "homeOverlayScale",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = displayedHorizontalOffsetPx
                                    scaleX = homeScale
                                    scaleY = homeScale
                                }
                        ) {
                            HomeScreen(
                                viewModel = homeViewModel,
                                onOpenSettings = {
                                    navController.navigateSingleTop(Routes.SETTINGS)
                                },
                                onOpenEditHomeApps = {
                                    navController.navigateSingleTop(Routes.SETTINGS_EDIT_HOME_APPS)
                                },
                                onOpenEditShortcuts = {
                                    navController.navigateSingleTop(Routes.SETTINGS_EDIT_SHORTCUTS)
                                },
                                onOpenGlobalSearch = {
                                    showGlobalSearch = true
                                },
                                onOpenRssFeed = {
                                    showRssFeed = true
                                },
                                onOpenWidgetPage = {
                                    activeSidePage = SidePageSlot(SwipeSide.RIGHT, SidePageKind.WIDGET_PAGE)
                                    horizontalOffsetPx = pageWidthPx
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // ── App Drawer overlay ─────────────────────────────────────
                // Single lightweight matte scrim + fast slide/fade avoids offscreen alpha layers
                // on Home and eliminates spring tail lag on 60Hz panels.
                val drawerEnterFade =
                    if (systemAnimationsEnabled) fadeIn(drawerFadeSpec()) else EnterTransition.None
                val drawerExitFade =
                    if (systemAnimationsEnabled) fadeOut(tween(FokusMotion.DRAWER_EXIT_DURATION_MS)) else ExitTransition.None
                val drawerEnterSlide =
                    if (systemAnimationsEnabled) {
                        slideInVertically(
                            animationSpec =
                                tween(
                                    durationMillis = FokusMotion.DRAWER_ENTER_DURATION_MS,
                                    easing = FokusMotion.LawnchairDecelerate,
                                ),
                            initialOffsetY = { it / 10 },
                        ) + fadeIn(tween(115, easing = FokusMotion.LawnchairDecelerate))
                    } else {
                        EnterTransition.None
                    }
                val drawerExitSlide =
                    if (systemAnimationsEnabled) {
                        slideOutVertically(
                            animationSpec =
                                tween(
                                    durationMillis = FokusMotion.DRAWER_EXIT_DURATION_MS,
                                    easing = FokusMotion.EmphasizedAccelerate,
                                ),
                            targetOffsetY = { it / 12 },
                        ) + fadeOut(tween(FokusMotion.DRAWER_EXIT_DURATION_MS - 25))
                    } else {
                        ExitTransition.None
                    }
                AnimatedVisibility(
                    visible = showDrawer,
                    enter = drawerEnterFade,
                    exit = drawerExitFade,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(DrawerOverlayScrimColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    )
                }
                AnimatedVisibility(
                    visible = showDrawer,
                    enter = drawerEnterSlide,
                    exit = drawerExitSlide,
                ) {
                    AppDrawerScreen(
                        viewModel = appDrawerViewModel,
                        onSettingsClick = {
                            navController.navigateSingleTop(Routes.SETTINGS)
                        },
                        onClose = { showDrawer = false }
                    )
                }
                AnimatedVisibility(
                    visible = showGlobalSearch,
                    enter = if (systemAnimationsEnabled) {
                        fadeIn(tween(FokusMotion.OVERLAY_ENTER_DURATION_MS, easing = FokusMotion.EmphasizedDecelerate)) +
                            slideInVertically(
                                animationSpec = tween(FokusMotion.OVERLAY_ENTER_DURATION_MS, easing = FokusMotion.EmphasizedDecelerate),
                                initialOffsetY = { -it / 16 },
                            )
                    } else EnterTransition.None,
                    exit = if (systemAnimationsEnabled) {
                        fadeOut(tween(FokusMotion.OVERLAY_EXIT_DURATION_MS)) +
                            slideOutVertically(
                                animationSpec = tween(FokusMotion.OVERLAY_EXIT_DURATION_MS, easing = FokusMotion.EmphasizedAccelerate),
                                targetOffsetY = { -it / 20 },
                            )
                    } else ExitTransition.None,
                ) {
                    GlobalSearchScreen(
                        onClose = { showGlobalSearch = false },
                        onOpenSettings = {
                            showGlobalSearch = false
                            navController.navigateSingleTop(Routes.SETTINGS_GLOBAL_SEARCH)
                        },
                    )
                }
                AnimatedVisibility(
                    visible = showRssFeed,
                    enter = if (systemAnimationsEnabled) {
                        fadeIn(tween(FokusMotion.OVERLAY_ENTER_DURATION_MS, easing = FokusMotion.EmphasizedDecelerate)) +
                            slideInVertically(
                                animationSpec = tween(FokusMotion.OVERLAY_ENTER_DURATION_MS, easing = FokusMotion.EmphasizedDecelerate),
                                initialOffsetY = { it / 20 },
                            )
                    } else EnterTransition.None,
                    exit = if (systemAnimationsEnabled) {
                        fadeOut(tween(FokusMotion.OVERLAY_EXIT_DURATION_MS))
                    } else ExitTransition.None,
                ) {
                    RssFeedScreen(
                        onClose = { showRssFeed = false },
                        onOpenSettings = {
                            showRssFeed = false
                            navController.navigateSingleTop(Routes.SETTINGS_RSS)
                        },
                        onOpenDigestSettings = {
                            showRssFeed = false
                            navController.navigateSingleTop(Routes.SETTINGS_DAILY_DIGEST)
                        },
                    )
                }
            }

            // =====================  SETTINGS  =====================
            fokusSettingsComposable(Routes.SETTINGS) {
                val settingsVm = settingsViewModel(componentActivity)
                SettingsScreen(
                    viewModel = settingsVm,
                    onNavigateBack = { navController.popBackStack() },
                    onEditHomeScreen = {
                        navController.navigateSingleTop(Routes.SETTINGS_EDIT_HOME_APPS)
                    },
                    onEditRightShortcuts = {
                        navController.navigateSingleTop(Routes.SETTINGS_EDIT_SHORTCUTS)
                    },
                    onOpenDeviceControlSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_DEVICE_CONTROL)
                    },
                    onOpenHomeWidgetsSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_HOME_WIDGETS)
                    },
                    onOpenAppearanceSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_APPEARANCE)
                    },
                    onOpenDrawerBehaviorSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_DRAWER_BEHAVIOR)
                    },
                    onOpenAppsManagementSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_APPS_MANAGEMENT)
                    },
                    onOpenGesturesSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_GESTURES)
                    },
                    onOpenGlobalSearchSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_GLOBAL_SEARCH)
                    },
                    onOpenRssSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_RSS)
                    },
                    backgroundScrim = Color.Black
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_GLOBAL_SEARCH) {
                GlobalSearchSettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_RSS) {
                RssSettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenGesturesSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_GESTURES)
                    },
                    onOpenRssFeed = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                        showRssFeed = true
                    },
                    onOpenDailyDigestSettings = {
                        navController.navigateSingleTop(Routes.SETTINGS_DAILY_DIGEST)
                    },
                    backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_DAILY_DIGEST) {
                DailyDigestSettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_GESTURES) {
                GesturesSettingsScreen(
                    viewModel = settingsViewModel(componentActivity),
                    onNavigateBack = { navController.popBackStack() },
                    backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_APPEARANCE) {
                AppearanceSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToHome = {
                            keyboardController?.hide()
                            showDrawer = false
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        },
                        backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_DRAWER_BEHAVIOR) {
                DrawerBehaviorSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_APPS_MANAGEMENT) {
                AppsManagementSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_HOME_WIDGETS) {
                HomeWidgetsSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        onOpenPomodoroSettings = {
                            navController.navigateSingleTop(Routes.SETTINGS_POMODORO)
                        },
                        backgroundScrim = Color.Black
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_POMODORO) {
                PomodoroSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        backgroundScrim = Color.Black,
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_PROFILE_NAMES) {
                ProfileNamesSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        backgroundScrim = Color.Black
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_DEVICE_CONTROL) {
                DeviceControlSettingsScreen(
                        viewModel = settingsViewModel(componentActivity),
                        onNavigateBack = { navController.popBackStack() },
                        backgroundScrim = Color.Black
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_EDIT_HOME_APPS) { editBackStackEntry ->
                val homeBackStackEntry = remember(editBackStackEntry) {
                    navController.getBackStackEntry(Routes.HOME)
                }
                val homeViewModel: HomeViewModel = hiltViewModel(homeBackStackEntry)
                // Run before first frame so edit lists are not briefly empty (only "All apps" visible).
                remember(editBackStackEntry.id) {
                    homeViewModel.startEditingHomeApps()
                    true
                }
                EditHomeAppsScreen(
                    viewModel = homeViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    backgroundScrim = Color.Black
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_EDIT_SHORTCUTS) { editBackStackEntry ->
                val homeBackStackEntry = remember(editBackStackEntry) {
                    navController.getBackStackEntry(Routes.HOME)
                }
                val homeViewModel: HomeViewModel = hiltViewModel(homeBackStackEntry)
                remember(editBackStackEntry.id) {
                    homeViewModel.startEditingShortcuts()
                    true
                }
                EditShortcutsScreen(
                    viewModel = homeViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenIconPicker = { index ->
                        navController.navigateSingleTop(Routes.iconPickerShortcut(index))
                    },
                    backgroundScrim = Color.Black
                )
            }

            fokusSettingsComposable(Routes.SETTINGS_ICON_PICKER_SHORTCUT) { entry ->
                val index = entry.arguments?.getString("index")?.toIntOrNull() ?: 0
                val homeBackStackEntry = remember(entry) {
                    navController.getBackStackEntry(Routes.HOME)
                }
                val homeViewModel: HomeViewModel = hiltViewModel(homeBackStackEntry)
                val editShortcuts by homeViewModel.editRightShortcuts.collectAsStateWithLifecycle()
                val storedIconKey = editShortcuts.getOrNull(index)?.iconName ?: "circle"
                IconPickerScreen(
                        storedIconKey = storedIconKey,
                        titleText = stringResource(R.string.edit_shortcuts_choose_icon),
                        onSelect = { name ->
                            homeViewModel.updateShortcutIcon(index, name)
                            navController.popBackStack()
                        },
                        onNavigateBack = { navController.popBackStack() },
                        backgroundScrim = Color.Black,
                )
            }
        }
        }
    }
    }
}

// ---- Swipe app launch ----

/**
 * Launches an app using a bottom-edge clip reveal.
 * This is kept direction-agnostic so the swipe gesture controls launcher movement,
 * while app open remains consistently vertical.
 */
private fun Activity.launchWithBottomReveal(target: ShortcutTarget) {
    if (target is ShortcutTarget.LauncherShortcut) {
        try {
            val launcherApps = getSystemService(LauncherApps::class.java)
            launcherApps?.startShortcut(
                target.packageName,
                target.shortcutId,
                null,
                null,
                Process.myUserHandle()
            )
        } catch (_: Exception) {
            // ignore launch failures
        }
        return
    }

    val intent = when (target) {
        is ShortcutTarget.App -> packageManager.getLaunchIntentForPackage(target.packageName)
        is ShortcutTarget.DeepLink -> parseDeepLinkIntent(target.intentUri)
        is ShortcutTarget.PhoneDial ->
            Intent(Intent.ACTION_DIAL, "tel:".toUri()).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        is ShortcutTarget.LauncherShortcut -> null
        is ShortcutTarget.WidgetPage -> null
        is ShortcutTarget.GlobalSearch -> null
        is ShortcutTarget.RssFeed -> null
        is ShortcutTarget.LauncherSettings -> null
        is ShortcutTarget.QuickSettings -> null
        is ShortcutTarget.UnlockPrivateSpace -> null
    } ?: return

    val root = window.decorView
    val width = if (root.width > 0) root.width else resources.displayMetrics.widthPixels
    val height = if (root.height > 0) root.height else resources.displayMetrics.heightPixels
    val centerX = (width / 2).coerceAtLeast(0)
    val bottomY = (height - 2).coerceAtLeast(0)

    val options = ActivityOptions.makeClipRevealAnimation(root, centerX, bottomY, 1, 1)
    startActivity(intent, options.toBundle())
}

private fun parseDeepLinkIntent(intentUri: String): Intent? {
    return try {
        Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME)
    } catch (_: Exception) {
        try {
            Intent(Intent.ACTION_VIEW, intentUri.toUri())
        } catch (_: Exception) {
            null
        }
    }
}
