package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.AuthManager
import com.example.data.ChispaAdMobController
import com.example.data.ChispaDeepLinkParser
import com.example.data.ChispaDeepLinkTarget
import com.example.data.ChispaNotifications
import com.example.data.ChispaTelemetry
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.findActivity
import com.example.model.Episode
import com.example.model.Series
import kotlinx.coroutines.delay
import com.example.ui.components.DailyCheckInDialog
import com.example.ui.components.InterstitialAdDialog
import com.example.ui.components.LegalPrivacyDialog
import com.example.ui.components.PremiumPaywallDialog
import com.example.ui.components.ReportContentDialog
import com.example.ui.navigation.ChispaTab
import com.example.ui.navigation.ChispaTransitions
import com.example.ui.navigation.RouteAdmin
import com.example.ui.navigation.RouteAuth
import com.example.ui.navigation.RouteMiEspacio
import com.example.ui.navigation.RouteNovedades
import com.example.ui.navigation.RouteParaTi
import com.example.ui.navigation.RoutePlayer
import com.example.ui.navigation.RoutePopular
import com.example.ui.navigation.RouteSearch
import com.example.ui.navigation.RouteSeriesDetail
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChispaSplashScreen
import com.example.ui.screens.MySpaceScreen
import com.example.ui.screens.NovedadesScreen
import com.example.ui.screens.ParaTiScreen
import com.example.ui.screens.PopularScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.VerticalPlayerScreen
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.ChispaTheme
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark
import com.example.viewmodel.ChispaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var pendingDeepLinkUri by mutableStateOf<String?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ChispaTelemetry.init(this)
        ChispaNotifications.ensureChannels(this)
        configureAppCheck(this, intent)
        pendingDeepLinkUri = extractDeepLinkUri(intent)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    initialDeepLinkUri = pendingDeepLinkUri,
                    onConsumeDeepLink = { pendingDeepLinkUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uri = extractDeepLinkUri(intent)
        if (!uri.isNullOrBlank()) {
            pendingDeepLinkUri = uri
        }
    }

    companion object {
        fun extractDeepLinkUri(intent: Intent?): String? {
            if (intent == null) return null
            val fromExtra = intent.getStringExtra(ChispaNotifications.EXTRA_DEEP_LINK_URI)
            if (!fromExtra.isNullOrBlank()) return fromExtra
            return intent.dataString?.takeIf { it.isNotBlank() }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChispaApp(
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    viewModel: ChispaViewModel = viewModel(factory = ChispaViewModel.factory(LocalContext.current)),
    showInitialSplash: Boolean = true,
    initialDeepLinkUri: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(currentUser?.uid) {
        viewModel.onAuthUserChanged(currentUser)
    }

    LaunchedEffect(Unit) {
        AuthManager.attemptAutoSignIn(context)
    }

    LaunchedEffect(uiState.monetizationConfig.adsTestMode) {
        viewModel.initializeMonetizationSdks(context)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.statusSnackbar) {
        val msg = uiState.statusSnackbar
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    var splashVisible by rememberSaveable {
        mutableStateOf(showInitialSplash && initialDeepLinkUri.isNullOrBlank())
    }
    var paywallEpisode by remember { mutableStateOf<Episode?>(null) }
    var showPaywall by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showCheckInDialog by remember { mutableStateOf(false) }
    var reportTargetSeries by remember { mutableStateOf<Series?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val isMainTab = currentDest?.let { dest ->
        dest.hasRoute<RouteParaTi>() ||
            dest.hasRoute<RoutePopular>() ||
            dest.hasRoute<RouteNovedades>() ||
            dest.hasRoute<RouteMiEspacio>()
    } ?: true

    val isPlayerRoute = currentDest?.hasRoute<RoutePlayer>() == true
    val isAuthRoute = currentDest?.hasRoute<RouteAuth>() == true
    val useRail = widthSizeClass != WindowWidthSizeClass.Compact

    fun navigateToTab(tab: ChispaTab) {
        snackbarHostState.currentSnackbarData?.dismiss()
        viewModel.clearSnackbar()
        viewModel.registerCountableAction("tab_${tab.name}")
        val target: Any = when (tab) {
            ChispaTab.PARA_TI -> RouteParaTi
            ChispaTab.POPULAR -> RoutePopular
            ChispaTab.NOVEDADES -> RouteNovedades
            ChispaTab.MI_ESPACIO -> RouteMiEspacio
        }
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchEpisode(seriesId: String, episodeNumber: Long, startSecondOverride: Int? = null) {
        val series = uiState.series.firstOrNull { it.id == seriesId }
        val ep = uiState.episodes.firstOrNull { it.seriesId == seriesId && it.episodeNumber == episodeNumber }
        if (series != null && !series.isPlayable) {
            navController.navigate(RouteSeriesDetail(seriesId)) { launchSingleTop = true }
            return
        }
        if (ep != null && !ep.hasPlayableContent) {
            viewModel.openEpisode(seriesId, episodeNumber, startSecondOverride)
            return
        }
        if (ep != null && !uiState.isEpisodeUnlocked(ep)) {
            paywallEpisode = ep
            showPaywall = true
            return
        }
        if (viewModel.openEpisode(seriesId, episodeNumber, startSecondOverride)) {
            snackbarHostState.currentSnackbarData?.dismiss()
            navController.navigate(RoutePlayer(seriesId, episodeNumber)) {
                launchSingleTop = true
            }
        }
    }

    fun openMicroDrama(drama: com.example.model.MicroDrama) {
        val linkedSeriesId = drama.seriesId?.takeIf { sid -> sid.isNotBlank() && uiState.series.any { it.id == sid } }
        if (linkedSeriesId != null) {
            val targetEp = drama.episodeNumber
            if (targetEp != null && uiState.episodes.any { it.seriesId == linkedSeriesId && it.episodeNumber == targetEp }) {
                launchEpisode(linkedSeriesId, targetEp)
            } else {
                viewModel.onSeriesOpened(linkedSeriesId)
                navController.navigate(RouteSeriesDetail(linkedSeriesId)) { launchSingleTop = true }
            }
        } else if (viewModel.openStandaloneMicroDrama(drama)) {
            snackbarHostState.currentSnackbarData?.dismiss()
            navController.navigate(RoutePlayer(drama.seriesId ?: drama.id, drama.episodeNumber ?: 1L)) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(initialDeepLinkUri, currentDest, uiState.series, uiState.episodes, uiState.microDramas) {
        if (currentDest == null) return@LaunchedEffect
        val rawUri = initialDeepLinkUri?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val target = ChispaDeepLinkParser.parse(rawUri)
        if (target == null) {
            splashVisible = false
            viewModel.showStatusMessage(context.getString(R.string.deeplink_unavailable))
            onConsumeDeepLink()
            return@LaunchedEffect
        }
        when (target) {
            is ChispaDeepLinkTarget.CheckIn -> {
                splashVisible = false
                showCheckInDialog = true
                onConsumeDeepLink()
            }
            is ChispaDeepLinkTarget.MyList -> {
                splashVisible = false
                navigateToTab(ChispaTab.MI_ESPACIO)
                onConsumeDeepLink()
            }
            is ChispaDeepLinkTarget.Series -> {
                val found = uiState.series.firstOrNull { it.id == target.seriesId }
                if (found != null) {
                    splashVisible = false
                    viewModel.onSeriesOpened(found.id)
                    navController.navigate(RouteSeriesDetail(found.id)) { launchSingleTop = true }
                    onConsumeDeepLink()
                } else {
                    if (uiState.currentUserId != null) delay(1500L)
                    if (uiState.series.none { it.id == target.seriesId }) {
                        splashVisible = false
                        viewModel.showStatusMessage(context.getString(R.string.deeplink_unavailable))
                        onConsumeDeepLink()
                    }
                }
            }
            is ChispaDeepLinkTarget.Episode -> {
                val foundSeries = uiState.series.firstOrNull { it.id == target.seriesId }
                val foundEp = uiState.episodes.firstOrNull {
                    it.seriesId == target.seriesId && it.episodeNumber == target.episodeNumber
                }
                if (foundSeries != null && foundEp != null) {
                    splashVisible = false
                    launchEpisode(foundSeries.id, foundEp.episodeNumber)
                    onConsumeDeepLink()
                } else if (foundSeries != null && uiState.currentUserId == null) {
                    splashVisible = false
                    viewModel.onSeriesOpened(foundSeries.id)
                    navController.navigate(RouteSeriesDetail(foundSeries.id)) { launchSingleTop = true }
                    onConsumeDeepLink()
                } else {
                    if (uiState.currentUserId != null) delay(1500L)
                    val retrySeries = uiState.series.firstOrNull { it.id == target.seriesId }
                    if (retrySeries != null) {
                        splashVisible = false
                        viewModel.onSeriesOpened(retrySeries.id)
                        navController.navigate(RouteSeriesDetail(retrySeries.id)) { launchSingleTop = true }
                    } else {
                        splashVisible = false
                        viewModel.showStatusMessage(context.getString(R.string.deeplink_unavailable))
                    }
                    onConsumeDeepLink()
                }
            }
            is ChispaDeepLinkTarget.MicroDrama -> {
                val foundDrama = uiState.microDramas.firstOrNull { it.id == target.microDramaId }
                if (foundDrama != null) {
                    splashVisible = false
                    openMicroDrama(foundDrama)
                    onConsumeDeepLink()
                } else {
                    if (uiState.currentUserId != null) delay(1500L)
                    if (uiState.microDramas.none { it.id == target.microDramaId }) {
                        splashVisible = false
                        viewModel.showStatusMessage(context.getString(R.string.deeplink_unavailable))
                        onConsumeDeepLink()
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (isPlayerRoute) 96.dp else 0.dp)
            )
        },
        topBar = {
            if (isMainTab) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = ChispaRed,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = CrispWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = CrispWhite
                            )
                        }
                    },
                    actions = {
                        Surface(
                            color = VipGoldDark,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clickable { showCheckInDialog = true }
                                .testTag("top_wallet_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MonetizationOn,
                                    contentDescription = stringResource(R.string.top_wallet_cd),
                                    tint = VipGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${uiState.effectiveCoinBalance}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VipGold,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        if (uiState.currentUserId == null) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { navController.navigate(RouteAuth) { launchSingleTop = true } },
                                border = BorderStroke(1.dp, ChispaRed.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("top_auth_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.top_auth_access),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrispWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = { navController.navigate(RouteSearch) },
                            modifier = Modifier.testTag("top_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.top_search_cd),
                                tint = CrispWhite
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianBg.copy(alpha = 0.92f),
                        titleContentColor = CrispWhite
                    ),
                    windowInsets = WindowInsets.statusBars
                )
            }
        },
        bottomBar = {
            if (isMainTab && !useRail) {
                NavigationBar(
                    containerColor = NoirSurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets.navigationBars,
                    modifier = Modifier.testTag("bottom_navigation_bar")
                ) {
                    ChispaTab.entries.forEach { tab ->
                        val selected = when (tab) {
                            ChispaTab.PARA_TI -> currentDest?.hasRoute<RouteParaTi>() == true
                            ChispaTab.POPULAR -> currentDest?.hasRoute<RoutePopular>() == true
                            ChispaTab.NOVEDADES -> currentDest?.hasRoute<RouteNovedades>() == true
                            ChispaTab.MI_ESPACIO -> currentDest?.hasRoute<RouteMiEspacio>() == true
                        }
                        val tabLabel = stringResource(tab.labelRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tabLabel
                                )
                            },
                            label = { Text(tabLabel, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ChispaRed,
                                selectedTextColor = CrispWhite,
                                unselectedIconColor = SilverMuted,
                                unselectedTextColor = SilverMuted,
                                indicatorColor = ChispaRed.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isMainTab && useRail) {
                NavigationRail(
                    containerColor = NoirSurface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("navigation_rail")
                ) {
                    Spacer(Modifier.size(12.dp))
                    ChispaTab.entries.forEach { tab ->
                        val selected = when (tab) {
                            ChispaTab.PARA_TI -> currentDest?.hasRoute<RouteParaTi>() == true
                            ChispaTab.POPULAR -> currentDest?.hasRoute<RoutePopular>() == true
                            ChispaTab.NOVEDADES -> currentDest?.hasRoute<RouteNovedades>() == true
                            ChispaTab.MI_ESPACIO -> currentDest?.hasRoute<RouteMiEspacio>() == true
                        }
                        val tabLabel = stringResource(tab.labelRes)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tabLabel
                                )
                            },
                            label = { Text(tabLabel) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ChispaRed,
                                selectedTextColor = CrispWhite,
                                unselectedIconColor = SilverMuted,
                                unselectedTextColor = SilverMuted,
                                indicatorColor = ChispaRed.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                NavHost(
                    navController = navController,
                    startDestination = RouteParaTi,
                    enterTransition = { ChispaTransitions.enterTransition(this) },
                    exitTransition = { ChispaTransitions.exitTransition(this) },
                    popEnterTransition = { ChispaTransitions.popEnterTransition(this) },
                    popExitTransition = { ChispaTransitions.popExitTransition(this) }
                ) {
                    composable<RouteParaTi> {
                        val isParaTiFocused = (currentDest?.hasRoute<RouteParaTi>() ?: true) &&
                            !splashVisible &&
                            !showPaywall &&
                            !showCheckInDialog &&
                            !showPrivacyDialog &&
                            reportTargetSeries == null &&
                            uiState.activeAd == null
                        ParaTiScreen(
                            seriesList = uiState.publicSeries,
                            episodes = uiState.episodes,
                            myListIds = uiState.myListIds,
                            likedSeriesIds = uiState.likedSeriesIds,
                            progressByEpisode = uiState.progressByEpisode,
                            isFeedActive = isParaTiFocused,
                            isEpisodeUnlocked = { uiState.isEpisodeUnlocked(it) },
                            videoQuality = playerState.videoQuality,
                            showSubtitles = playerState.showSubtitles,
                            playbackSpeed = playerState.playbackSpeed,
                            onSelectVideoQuality = { viewModel.setVideoQuality(it) },
                            onToggleSubtitles = { viewModel.toggleSubtitles() },
                            onCyclePlaybackSpeed = { viewModel.cyclePlaybackSpeed() },
                            onOpenSeries = { series ->
                                viewModel.onSeriesOpened(series.id)
                                navController.navigate(RouteSeriesDetail(series.id))
                            },
                            onStartOrContinue = { series, epNum, startSec ->
                                launchEpisode(series.id, epNum, startSec)
                            },
                            onLockedEpisodeClick = { ep ->
                                paywallEpisode = ep
                                showPaywall = true
                            },
                            onProgressUpdate = { series, ep, posSec ->
                                viewModel.recordLandingProgress(series.id, ep, posSec)
                            },
                            onToggleMyList = { seriesId ->
                                viewModel.toggleMyList(seriesId)
                            },
                            onToggleLike = { seriesId ->
                                viewModel.toggleSeriesLike(seriesId)
                            },
                            onShareSeries = { series ->
                                viewModel.shareSeries(context, series)
                            }
                        )
                    }

                    composable<RoutePopular> {
                        PopularScreen(
                            seriesList = uiState.popularSeries,
                            config = uiState.monetizationConfig,
                            isUserPremium = uiState.hasActivePremiumSubscription,
                            continueWatching = uiState.continueWatching,
                            recommendedSeries = uiState.recommendedSeries,
                            recentSeries = uiState.publicSeries.sortedByDescending { it.createdAt?.seconds ?: 0L },
                            microDramas = uiState.microDramas,
                            onOpenSeries = { series ->
                                viewModel.onSeriesOpened(series.id)
                                navController.navigate(RouteSeriesDetail(series.id))
                            },
                            onContinueEpisode = { entry ->
                                launchEpisode(entry.series.id, entry.episode.episodeNumber)
                            },
                            onToggleMicroDramaFavorite = { dramaId ->
                                viewModel.toggleMicroDramaFavorite(dramaId)
                            },
                            onToggleMicroDramaBookmark = { dramaId ->
                                viewModel.toggleMicroDramaBookmark(dramaId)
                            },
                            onOpenMicroDrama = { drama ->
                                openMicroDrama(drama)
                            },
                            onUpgradeClick = {
                                paywallEpisode = null
                                showPaywall = true
                            },
                            onBannerDisplayed = { viewModel.onBannerDisplayed(it) }
                        )
                    }

                    composable<RouteNovedades> {
                        NovedadesScreen(
                            recentReleases = uiState.recentReleases,
                            upcomingSeries = uiState.publicSeries.filter { !it.isPlayable },
                            config = uiState.monetizationConfig,
                            isUserPremium = uiState.hasActivePremiumSubscription,
                            isEpisodeUnlocked = { uiState.isEpisodeUnlocked(it) },
                            onOpenEpisode = { series, ep ->
                                launchEpisode(series.id, ep.episodeNumber)
                            },
                            onOpenSeries = { series ->
                                viewModel.onSeriesOpened(series.id)
                                navController.navigate(RouteSeriesDetail(series.id))
                            },
                            onUpgradeClick = {
                                paywallEpisode = null
                                showPaywall = true
                            },
                            onBannerDisplayed = { viewModel.onBannerDisplayed(it) }
                        )
                    }

                    composable<RouteMiEspacio> {
                        MySpaceScreen(
                            uiState = uiState,
                            onOpenAuthClick = { navController.navigate(RouteAuth) { launchSingleTop = true } },
                            onSignInClick = { viewModel.signInWithGoogle(context) },
                            onSignOutClick = { viewModel.signOut(context) },
                            onOpenSeries = { series ->
                                viewModel.onSeriesOpened(series.id)
                                navController.navigate(RouteSeriesDetail(series.id))
                            },
                            onContinueEpisode = { entry ->
                                launchEpisode(entry.series.id, entry.episode.episodeNumber)
                            },
                            onToggleMicroDramaFavorite = { dramaId ->
                                viewModel.toggleMicroDramaFavorite(dramaId)
                            },
                            onToggleMicroDramaBookmark = { dramaId ->
                                viewModel.toggleMicroDramaBookmark(dramaId)
                            },
                            onOpenMicroDrama = { drama ->
                                openMicroDrama(drama)
                            },
                            onOpenPlans = {
                                paywallEpisode = null
                                showPaywall = true
                            },
                            onOpenCheckIn = { showCheckInDialog = true },
                            onOpenPrivacy = { showPrivacyDialog = true },
                            onOpenAdmin = { navController.navigate(RouteAdmin) },
                            onRestorePurchases = { viewModel.restorePlayPurchases(context) },
                            onDeleteAccountClick = { viewModel.deleteUserAccount(context) },
                            onToggleNotifications = { enabled -> viewModel.setNotificationsEnabled(context, enabled) },
                            onBannerDisplayed = { viewModel.onBannerDisplayed(it) }
                        )
                    }

                    composable<RouteAuth> {
                        AuthScreen(
                            isSignedIn = uiState.currentUserId != null,
                            isAuthBusy = uiState.isAuthBusy,
                            authMessage = uiState.authMessage,
                            onGoogleSignInClick = { viewModel.signInWithGoogle(context) },
                            onContinueAsGuest = { navController.popBackStack() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSearch> {
                        SearchScreen(
                            query = uiState.searchQuery,
                            results = searchResults,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            onClear = { viewModel.clearSearch() },
                            onOpenSeries = { series ->
                                viewModel.onSeriesOpened(series.id)
                                navController.navigate(RouteSeriesDetail(series.id))
                            },
                            onOpenEpisode = { series, ep ->
                                launchEpisode(series.id, ep.episodeNumber)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSeriesDetail> { backStack ->
                        val args = backStack.toRoute<RouteSeriesDetail>()
                        val series = uiState.series.firstOrNull { it.id == args.seriesId }
                        val seriesEpisodes = uiState.episodes.filter { it.seriesId == args.seriesId }
                        val similar = remember(series, uiState.publicSeries) {
                            if (series == null) emptyList()
                            else uiState.publicSeries.filter { candidate ->
                                candidate.id != series.id && (
                                    candidate.category.equals(series.category, ignoreCase = true) ||
                                        candidate.tags.any { tag -> series.tags.contains(tag) }
                                    )
                            }.ifEmpty { uiState.publicSeries.filter { it.id != series.id } }.take(6)
                        }
                        SeriesDetailScreen(
                            series = series,
                            episodes = seriesEpisodes,
                            inMyList = args.seriesId in uiState.myListIds,
                            isLiked = args.seriesId in uiState.likedSeriesIds,
                            progressByEpisode = uiState.progressByEpisode,
                            config = uiState.monetizationConfig,
                            isUserPremium = uiState.hasActivePremiumSubscription,
                            isEpisodeUnlocked = { uiState.isEpisodeUnlocked(it) },
                            similarSeries = similar,
                            onOpenSeries = { other ->
                                viewModel.onSeriesOpened(other.id)
                                navController.navigate(RouteSeriesDetail(other.id))
                            },
                            onBack = { navController.popBackStack() },
                            onPlayEpisode = { s, ep -> launchEpisode(s.id, ep.episodeNumber) },
                            onLockedEpisodeClick = { ep ->
                                paywallEpisode = ep
                                showPaywall = true
                            },
                            onUnavailableEpisodeClick = { ep ->
                                viewModel.openEpisode(args.seriesId, ep.episodeNumber)
                            },
                            onToggleMyList = { viewModel.toggleMyList(it) },
                            onToggleLike = { viewModel.toggleSeriesLike(it) },
                            onShareSeries = { viewModel.shareSeries(context, it) },
                            onReportSeries = { reportTargetSeries = it },
                            onUpgradeClick = {
                                paywallEpisode = null
                                showPaywall = true
                            },
                            onBannerDisplayed = { viewModel.onBannerDisplayed(it) }
                        )
                    }

                    composable<RoutePlayer> { backStack ->
                        val args = backStack.toRoute<RoutePlayer>()
                        LaunchedEffect(args.seriesId, args.episodeNumber) {
                            val current = playerState
                            if (!current.isPreviewMode && (current.series?.id != args.seriesId || current.episode?.episodeNumber != args.episodeNumber)) {
                                val hasSeriesInCatalog = uiState.series.any { it.id == args.seriesId }
                                val standaloneDrama = if (!hasSeriesInCatalog) {
                                    uiState.microDramas.firstOrNull { it.id == args.seriesId }
                                } else {
                                    null
                                }
                                if (standaloneDrama != null) {
                                    viewModel.openStandaloneMicroDrama(standaloneDrama)
                                } else {
                                    viewModel.openEpisode(args.seriesId, args.episodeNumber)
                                }
                            }
                        }
                        DisposableEffect(Unit) {
                            onDispose {
                                viewModel.closePlayer()
                            }
                        }
                        val standaloneId = playerState.standaloneMicroDramaId
                        val hasRealSeriesPage = standaloneId == null ||
                            uiState.series.any { it.id == playerState.series?.id }
                        VerticalPlayerScreen(
                            playerState = playerState,
                            progressByEpisode = uiState.progressByEpisode,
                            isEpisodeUnlocked = { uiState.isEpisodeUnlocked(it) },
                            coinBalance = uiState.effectiveCoinBalance,
                            effectiveCoinCost = { uiState.effectiveCoinCost(it) },
                            rewardedAdsRemainingToday = uiState.rewardedAdsRemainingToday,
                            isInMyList = if (standaloneId != null) {
                                standaloneId in uiState.myListMicroDramaIds ||
                                    (uiState.microDramas.firstOrNull { it.id == standaloneId }?.inMyList == true)
                            } else {
                                (playerState.series?.id ?: args.seriesId) in uiState.myListIds
                            },
                            isSeriesLiked = if (standaloneId != null) {
                                standaloneId in uiState.likedMicroDramaIds
                            } else {
                                (playerState.series?.id ?: args.seriesId) in uiState.likedSeriesIds
                            },
                            showSeriesInfoAction = !playerState.isPreviewMode && hasRealSeriesPage,
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onSetPlaying = { viewModel.setPlaying(it) },
                            onSeekTo = { viewModel.seekToSecond(it) },
                            onTick = { viewModel.onPlaybackTick(it) },
                            onCyclePlaybackSpeed = { viewModel.cyclePlaybackSpeed() },
                            onSelectVideoQuality = { viewModel.setVideoQuality(it) },
                            onSelectLanguage = { viewModel.setPreferredLanguage(it) },
                            onVolumeChange = { viewModel.setVolume(it) },
                            onToggleMute = { viewModel.toggleMute() },
                            onToggleFullscreen = { viewModel.toggleFullscreen() },
                            onToggleSubtitles = { viewModel.toggleSubtitles() },
                            onToggleMyList = {
                                if (standaloneId != null) {
                                    viewModel.toggleMicroDramaBookmark(standaloneId)
                                } else {
                                    viewModel.toggleMyList(it)
                                }
                            },
                            onToggleLike = {
                                if (standaloneId != null) {
                                    viewModel.toggleMicroDramaLike(standaloneId)
                                } else {
                                    viewModel.toggleSeriesLike(it)
                                }
                            },
                            onShareSeries = { s ->
                                if (standaloneId != null) {
                                    viewModel.shareMicroDrama(context, standaloneId, s.title)
                                } else {
                                    val epNum = playerState.episode?.episodeNumber
                                    if (epNum != null) {
                                        viewModel.shareEpisode(context, s, epNum)
                                    } else {
                                        viewModel.shareSeries(context, s)
                                    }
                                }
                            },
                            onOpenSeriesInfo = { s ->
                                viewModel.onSeriesOpened(s.id)
                                viewModel.closePlayer()
                                val poppedToExisting = navController.popBackStack(
                                    RouteSeriesDetail(s.id),
                                    inclusive = false
                                )
                                if (!poppedToExisting) {
                                    navController.navigate(RouteSeriesDetail(s.id)) {
                                        popUpTo<RoutePlayer> { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onSelectEpisode = { epNum ->
                                val sid = playerState.series?.id ?: args.seriesId
                                viewModel.openEpisode(sid, epNum)
                            },
                            onLockedEpisodeClick = { ep ->
                                paywallEpisode = ep
                                showPaywall = true
                            },
                            onUnlockWithCoins = { ep ->
                                viewModel.unlockEpisodeWithCoins(ep) {
                                    viewModel.openEpisode(ep.seriesId, ep.episodeNumber)
                                }
                            },
                            onUnlockWithRewardedAd = { ep ->
                                viewModel.unlockEpisodeWithRewardedAd(context, ep.id) {
                                    viewModel.openEpisode(ep.seriesId, ep.episodeNumber)
                                }
                            },
                            onFinishEpisodeNow = { viewModel.onEpisodeCompleted() },
                            onContinueNow = { viewModel.continueNextEpisodeNow() },
                            onCancelAutoplay = { viewModel.cancelAutoplay() },
                            onSetPlayerError = { viewModel.setPlayerError(it) },
                            onBack = {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                viewModel.clearSnackbar()
                                viewModel.closePlayer()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable<RouteAdmin> {
                        AdminScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshAdminData() },
                            onSaveSeries = { s, isNew -> viewModel.saveSeriesAdmin(s, isNew) },
                            onSaveEpisode = { ep, isNew -> viewModel.saveEpisodeAdmin(ep, isNew) },
                            onSaveMonetization = { cfg -> viewModel.saveMonetizationAdmin(cfg) },
                            onVerifyPayment = { uid, payment, status ->
                                viewModel.verifyAdminPayment(uid, payment, status)
                            },
                            onToggleUserBlocked = { target, blocked ->
                                viewModel.toggleUserBlockedAdmin(target, blocked)
                            },
                            onObserveStudioEpisodes = { pid ->
                                viewModel.observeStudioProjectEpisodes(pid)
                            },
                            onClearAiStatus = { viewModel.clearAiStudioStatus() },
                            onCreateStudioSeriesWithAi = { brief, onCreated ->
                                viewModel.createStudioSeriesWithAi(brief, onCreated)
                            },
                            onSaveStudioBible = { proj, bible ->
                                viewModel.saveStudioBible(proj, bible)
                            },
                            onSaveExternalProviders = { proj, cfg ->
                                viewModel.saveExternalProviders(proj, cfg)
                            },
                            onGenerateNextStudioEpisode = { proj, epNum, notes, allowOverride ->
                                viewModel.generateNextStudioEpisodeWithAi(proj, epNum, notes, allowOverride)
                            },
                            onSaveStudioEpisodeDraft = { ep, label, note, allowOverride ->
                                viewModel.saveStudioEpisodeDraft(ep, label, note, allowOverride)
                            },
                            onApproveOrRejectStudioScript = { ep, approved ->
                                viewModel.approveOrRejectStudioScript(ep, approved)
                            },
                            onRegenerateScene = { proj, ep, sceneNum, instr, allowOverride ->
                                viewModel.regenerateSceneWithAi(proj, ep, sceneNum, instr, allowOverride)
                            },
                            onRewriteEpisode = { proj, ep, instr, allowOverride ->
                                viewModel.rewriteEpisodeWithAi(proj, ep, instr, allowOverride)
                            },
                            onLoadScriptVersions = { pid, epId ->
                                viewModel.loadScriptVersions(pid, epId)
                            },
                            onRestoreScriptVersion = { pid, currentEp, version ->
                                viewModel.restoreScriptVersion(pid, currentEp, version)
                            },
                            onExportScript = { proj, ep ->
                                viewModel.exportEpisodeScript(context, proj, ep)
                            },
                            onExportProductionPack = { proj, ep ->
                                viewModel.exportProductionPackJson(context, proj, ep)
                            },
                            onDispatchSceneMedia = { proj, ep, scene, mediaKind ->
                                viewModel.dispatchSceneMediaJob(proj, ep, scene, mediaKind)
                            },
                            onSaveStudioProjectDetails = { proj ->
                                viewModel.saveStudioProjectDetails(proj)
                            },
                            onPreviewStudioEpisode = { proj, ep ->
                                if (viewModel.previewStudioEpisode(proj, ep)) {
                                    val sid = proj.linkedSeriesId.ifBlank { proj.projectId }
                                    navController.navigate(RoutePlayer(sid, ep.episodeNumber)) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onPublishStudioEpisode = { proj, ep, pub ->
                                viewModel.publishStudioEpisodeToCatalog(proj, ep, pub)
                            },
                            onSaveMicroDrama = { drama, isNew ->
                                viewModel.saveMicroDramaAdmin(drama, isNew)
                            },
                            onDeleteMicroDrama = { dramaId ->
                                viewModel.deleteMicroDramaAdmin(dramaId)
                            },
                            onResolveReport = { report, status, note, hideTarget ->
                                viewModel.resolveContentReportAdmin(report, status, note, hideTarget)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    // Interstitial Ad (Test Dialog in test mode, real AdMob Interstitial when live) — strictly forbidden during active playback, 3s countdown, Auth, or Splash!
    val activeAd = uiState.activeAd
    if (activeAd != null && !isPlayerRoute && !isAuthRoute && !splashVisible) {
        if (!activeAd.isTestMode) {
            LaunchedEffect(activeAd.id) {
                ChispaAdMobController.showInterstitialOrFallback(
                    activity = context.findActivity(),
                    adUnitId = activeAd.adUnitId,
                    onShownAndDismissed = { viewModel.dismissAd() },
                    onUnavailable = { viewModel.dismissAd() }
                )
            }
        } else {
            InterstitialAdDialog(
                ad = activeAd,
                onDismiss = { viewModel.dismissAd() }
            )
        }
    }

    if (showPaywall) {
        val currentLocked = paywallEpisode
        PremiumPaywallDialog(
            lockedEpisode = currentLocked,
            config = uiState.monetizationConfig,
            isSignedIn = uiState.currentUserId != null,
            playOffers = uiState.playProductOffers,
            hasPendingVerification = uiState.hasPendingPaymentVerification,
            coinBalance = uiState.effectiveCoinBalance,
            episodeCoinCost = currentLocked?.let { uiState.effectiveCoinCost(it) }
                ?: uiState.monetizationConfig.defaultEpisodeCoinCost,
            rewardedAdsRemainingToday = uiState.rewardedAdsRemainingToday,
            onSignInClick = {
                showPaywall = false
                navController.navigate(RouteAuth) { launchSingleTop = true }
            },
            onUnlockWithTestAd = { epId ->
                viewModel.unlockEpisodeWithRewardedAd(context, epId)
            },
            onUnlockWithCoins = { ep ->
                viewModel.unlockEpisodeWithCoins(ep)
            },
            onOpenCheckIn = { showCheckInDialog = true },
            onRequestPayment = { type, id, amount ->
                viewModel.purchaseWithGooglePlay(context, type, id, amount)
            },
            onOpenStripeCheckout = {
                viewModel.openExternalStripeCheckout(context)
            },
            onDismiss = { showPaywall = false }
        )
    }

    if (showCheckInDialog && !isPlayerRoute) {
        DailyCheckInDialog(
            coinBalance = uiState.effectiveCoinBalance,
            currentStreak = uiState.effectiveCheckInStreak,
            canClaimToday = uiState.canClaimDailyCheckIn,
            onClaimToday = { viewModel.claimDailyCheckIn() },
            onOpenStore = {
                paywallEpisode = null
                showPaywall = true
            },
            onDismiss = { showCheckInDialog = false }
        )
    }

    if (showPrivacyDialog) {
        LegalPrivacyDialog(
            initialGdprConsent = uiState.localSnapshot.gdprConsent,
            initialAnalyticsOptIn = uiState.localSnapshot.analyticsOptIn,
            privacyPolicyUrl = uiState.monetizationConfig.privacyPolicyUrl,
            termsOfServiceUrl = uiState.monetizationConfig.termsOfServiceUrl,
            showAdConsentButton = !uiState.monetizationConfig.adsTestMode &&
                ChispaAdMobController.isPrivacyOptionsRequired(context),
            onManageAdConsent = {
                ChispaAdMobController.showPrivacyOptionsForm(context.findActivity()) { canRequest ->
                    viewModel.saveConsent(
                        gdprConsent = uiState.localSnapshot.gdprConsent,
                        analyticsOptIn = canRequest
                    )
                }
            },
            onSaveConsent = { gdpr, analytics ->
                viewModel.saveConsent(gdpr, analytics)
            },
            onDismiss = { showPrivacyDialog = false }
        )
    }

    val pendingReportSeries = reportTargetSeries
    if (pendingReportSeries != null && !splashVisible) {
        ReportContentDialog(
            targetTitle = pendingReportSeries.title,
            onSubmit = { reason, details ->
                viewModel.submitContentReport(
                    targetType = "series",
                    targetId = pendingReportSeries.id,
                    targetTitle = pendingReportSeries.title,
                    reason = reason,
                    details = details
                )
            },
            onDismiss = { reportTargetSeries = null }
        )
    }

    AnimatedVisibility(
        visible = splashVisible,
        exit = fadeOut(animationSpec = tween(durationMillis = 420)) +
            scaleOut(targetScale = 1.05f, animationSpec = tween(durationMillis = 420))
    ) {
        ChispaSplashScreen(
            onFinished = { splashVisible = false }
        )
    }
}
