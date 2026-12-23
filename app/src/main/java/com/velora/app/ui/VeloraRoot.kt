package com.velora.app.ui

import android.app.Activity
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.velora.app.ui.navigation.VeloraRoutes
import com.velora.feature.downloads.DownloadsScreen
import com.velora.app.ui.setup.SetupGuideScreen
import com.velora.core.designsystem.components.VeloraBottomNav
import com.velora.core.designsystem.components.VeloraNavItem
import com.velora.core.designsystem.components.VeloraSplashScreen
import com.velora.core.domain.model.MediaItem
import com.velora.feature.auth.AuthScreen
import com.velora.feature.details.DetailsScreen
import com.velora.feature.home.HomeScreen
import com.velora.feature.mylist.MyListScreen
import com.velora.feature.notifications.NotificationsScreen
import com.velora.feature.player.PlayerScreen
import com.velora.feature.profiles.ProfilesScreen
import com.velora.feature.search.SearchScreen
import com.velora.feature.splash.OnboardingScreen
import com.velora.feature.settings.SettingsScreen

/** Motion budget: screen transitions stay within 200–300ms. */
private const val TRANSITION_MILLIS = 260

/**
 * App shell: animated splash, the auth gate, then the main scaffold with
 * bottom navigation and the Navigation Compose host.
 *
 * The gate is driven by [AppViewModel.gate]:
 *  * [AppGate.Loading] — restoring the session,
 *  * [AppGate.BackendNotConfigured] — no Supabase project in this build,
 *  * [AppGate.SignedOut] — welcome / sign-in / sign-up,
 *  * [AppGate.NeedsProfile] — "who's watching?",
 *  * [AppGate.Ready] — the app itself.
 *
 * Velora ships no demo catalog, so an unconfigured build shows the setup guide
 * rather than invented films.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VeloraRoot(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    authRedirectUrl: String? = null,
    onAuthRedirectConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
    appViewModel: AppViewModel = hiltViewModel(),
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }

    val gate by appViewModel.gate.collectAsState()
    val deepLinkError by appViewModel.deepLinkError.collectAsState()
    val needsOnboarding by appViewModel.showOnboarding.collectAsState()
    val setupGuidePath = appViewModel.setupGuidePath

    // Google sign-in returns through velora://login-callback.
    LaunchedEffect(authRedirectUrl) {
        authRedirectUrl?.let {
            appViewModel.onAuthRedirect(it)
            onAuthRedirectConsumed()
        }
    }

    // Keep status/navigation bar icons readable against the active theme.
    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }

    if (showSplash) {
        VeloraSplashScreen(onFinished = { showSplash = false })
        return
    }

    // First run only: three-page introduction, then the auth gate.
    if (needsOnboarding) {
        OnboardingScreen(onFinished = appViewModel::onOnboardingFinished)
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // The player draws edge to edge (immersive system bars), so it must not
    // receive the Scaffold's inset padding.
    val isPlayerRoute = currentRoute?.startsWith("player/") == true

    // Realtime runs while the app is on screen and closes when it leaves, so a
    // stale socket is never left open in the background.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appViewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> appViewModel.onAppForegrounded()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> appViewModel.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(deepLinkError) {
        deepLinkError?.let {
            snackbarHostState.showSnackbar(it)
            appViewModel.clearDeepLinkError()
        }
    }

    // The single poster currently morphing into the Details artwork. Keeping
    // only one active id guarantees unique shared-element keys even when the
    // same title appears in several rows.
    var sharedMediaId by remember { mutableStateOf<String?>(null) }

    fun openDetails(mediaId: String) {
        sharedMediaId = mediaId
        navController.navigate(VeloraRoutes.details(mediaId))
    }

    fun openPlayer(mediaId: String, season: Int? = null, episode: Int? = null) {
        sharedMediaId = null
        navController.navigate(VeloraRoutes.player(mediaId, season, episode))
    }

    fun openSetup() {
        navController.navigate(VeloraRoutes.SETUP)
    }

    fun openNotifications() {
        navController.navigate(VeloraRoutes.NOTIFICATIONS)
    }

    /** Jumps to a bottom-bar tab from anywhere (used by notification taps). */
    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val navItems = listOf(
        VeloraNavItem(VeloraRoutes.HOME, "Home", Icons.Filled.Home),
        VeloraNavItem(VeloraRoutes.SEARCH, "Search", Icons.Filled.Search),
        VeloraNavItem(VeloraRoutes.DOWNLOADS, "Downloads", Icons.Filled.Download),
        VeloraNavItem(VeloraRoutes.MY_LIST, "My List", Icons.Filled.Bookmark),
        VeloraNavItem(VeloraRoutes.SETTINGS, "Settings", Icons.Filled.Settings),
    )

    // Before a profile is chosen there is no tab bar to show.
    val showBottomBar = currentRoute != null &&
        currentRoute in VeloraRoutes.topLevel &&
        gate is AppGate.Ready

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                VeloraBottomNav(
                    items = navItems,
                    selectedRoute = currentRoute ?: VeloraRoutes.HOME,
                    onItemSelected = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { padding ->
        SharedTransitionLayout {
            NavHost(
                navController = navController,
                startDestination = startDestinationFor(gate),
                modifier = if (isPlayerRoute) Modifier else Modifier.padding(padding),
            ) {
                composable(route = VeloraRoutes.AUTH) {
                    AuthScreen(
                        setupGuidePath = setupGuidePath,
                        onOpenSetup = ::openSetup,
                    )
                }

                composable(route = VeloraRoutes.PROFILES) {
                    ProfilesScreen(
                        setupGuidePath = setupGuidePath,
                        onProfileChosen = {
                            navController.navigate(VeloraRoutes.HOME) {
                                popUpTo(VeloraRoutes.PROFILES) { inclusive = true }
                            }
                        },
                        onOpenSetup = ::openSetup,
                    )
                }

                composable(route = VeloraRoutes.SETUP) {
                    SetupGuideScreen(onBack = { navController.popBackStack() })
                }

                composable(route = VeloraRoutes.HOME) {
                    val visibilityScope: AnimatedContentScope = this
                    val posterModifier = sharedPosterModifier(
                        mediaId = sharedMediaId,
                        visibilityScope = visibilityScope,
                        sharedScope = this@SharedTransitionLayout,
                    )
                    HomeScreen(
                        setupGuidePath = setupGuidePath,
                        onOpenSetup = ::openSetup,
                        onMediaClick = ::openDetails,
                        onPlayClick = { mediaId -> openPlayer(mediaId) },
                        onNotificationsClick = ::openNotifications,
                        posterModifier = posterModifier,
                    )
                }

                composable(route = VeloraRoutes.SEARCH) {
                    val visibilityScope: AnimatedContentScope = this
                    val posterModifier = sharedPosterModifier(
                        mediaId = sharedMediaId,
                        visibilityScope = visibilityScope,
                        sharedScope = this@SharedTransitionLayout,
                    )
                    SearchScreen(
                        setupGuidePath = setupGuidePath,
                        onOpenSetup = ::openSetup,
                        onMediaClick = ::openDetails,
                        posterModifier = posterModifier,
                    )
                }

                composable(route = VeloraRoutes.MY_LIST) {
                    val visibilityScope: AnimatedContentScope = this
                    val posterModifier = sharedPosterModifier(
                        mediaId = sharedMediaId,
                        visibilityScope = visibilityScope,
                        sharedScope = this@SharedTransitionLayout,
                    )
                    MyListScreen(
                        onMediaClick = ::openDetails,
                        onBrowseClick = {
                            navController.navigate(VeloraRoutes.HOME) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                            }
                        },
                        posterModifier = posterModifier,
                    )
                }

                composable(
                    route = VeloraRoutes.DETAILS,
                    enterTransition = {
                        slideInHorizontally(
                            animationSpec = tween(TRANSITION_MILLIS),
                            initialOffsetX = { it / 6 },
                        ) + fadeIn(tween(TRANSITION_MILLIS))
                    },
                    exitTransition = { fadeOut(tween(TRANSITION_MILLIS)) },
                    popEnterTransition = { fadeIn(tween(TRANSITION_MILLIS)) },
                    popExitTransition = {
                        slideOutHorizontally(
                            animationSpec = tween(TRANSITION_MILLIS),
                            targetOffsetX = { it / 6 },
                        ) + fadeOut(tween(TRANSITION_MILLIS))
                    },
                ) { entry ->
                    val mediaId = entry.arguments?.getString(VeloraRoutes.ARG_MEDIA_ID).orEmpty()
                    val visibilityScope: AnimatedContentScope = this
                    val sharedScope = this@SharedTransitionLayout
                    val artworkModifier = with(sharedScope) {
                        Modifier.sharedElement(
                            sharedContentState = rememberSharedContentState(key = "art-$mediaId"),
                            animatedVisibilityScope = visibilityScope,
                        )
                    }
                    DetailsScreen(
                        setupGuidePath = setupGuidePath,
                        onOpenSetup = ::openSetup,
                        onBack = { navController.popBackStack() },
                        onMediaClick = ::openDetails,
                        onPlayClick = { id, season, episode -> openPlayer(id, season, episode) },
                        posterModifier = artworkModifier,
                    )
                }

                composable(
                    route = VeloraRoutes.PLAYER,
                    arguments = listOf(
                        navArgument(VeloraRoutes.ARG_MEDIA_ID) { type = NavType.StringType },
                        navArgument(VeloraRoutes.ARG_SEASON) {
                            type = NavType.IntType
                            defaultValue = 0
                        },
                        navArgument(VeloraRoutes.ARG_EPISODE) {
                            type = NavType.IntType
                            defaultValue = 0
                        },
                    ),
                ) {
                    PlayerScreen(onBack = { navController.popBackStack() })
                }

                composable(route = VeloraRoutes.DOWNLOADS) { DownloadsScreen() }

                composable(route = VeloraRoutes.NOTIFICATIONS) {
                    NotificationsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenMedia = ::openDetails,
                        onOpenHome = { openTab(VeloraRoutes.HOME) },
                        onOpenMyList = { openTab(VeloraRoutes.MY_LIST) },
                        onOpenDownloads = { openTab(VeloraRoutes.DOWNLOADS) },
                    )
                }

                composable(route = VeloraRoutes.SETTINGS) {
                    SettingsScreen(
                        setupGuidePath = setupGuidePath,
                        onOpenSetup = ::openSetup,
                        onManageProfiles = { navController.navigate(VeloraRoutes.PROFILES) },
                        onSignedOut = {
                            navController.navigate(VeloraRoutes.AUTH) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        },
                    )
                }
            }
        }
    }

    // React to gate changes that happen after the first composition:
    // sign-in, sign-out, account deletion, profile selection.
    LaunchedEffect(gate) {
        val target = startDestinationFor(gate)
        val current = navController.currentDestination?.route
        if (target != current && gate !is AppGate.Loading) {
            runCatching {
                navController.navigate(target) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        }
    }
}

/** Maps the auth gate onto the destination the shell should be showing. */
private fun startDestinationFor(gate: AppGate): String = when (gate) {
    AppGate.Loading -> VeloraRoutes.HOME
    AppGate.BackendNotConfigured -> VeloraRoutes.SETUP
    AppGate.SignedOut -> VeloraRoutes.AUTH
    AppGate.NeedsProfile -> VeloraRoutes.PROFILES
    is AppGate.Ready -> VeloraRoutes.HOME
}

/**
 * Builds the shared-element modifier applied to the poster card that is
 * morphing into the Details artwork.
 *
 * Only the tapped card participates (its id matches [mediaId]), so shared
 * element keys stay unique even when a title appears in several rows. To turn
 * shared transitions off, return `{ Modifier }` here — nothing else changes.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun sharedPosterModifier(
    mediaId: String?,
    visibilityScope: AnimatedContentScope,
    sharedScope: SharedTransitionScope,
): (MediaItem) -> Modifier {
    val sharedContentState = mediaId?.let {
        with(sharedScope) { rememberSharedContentState(key = "art-$it") }
    }
    return { item ->
        if (sharedContentState != null && item.id == mediaId) {
            with(sharedScope) {
                Modifier.sharedElement(
                    sharedContentState = sharedContentState,
                    animatedVisibilityScope = visibilityScope,
                )
            }
        } else {
            Modifier
        }
    }
}
