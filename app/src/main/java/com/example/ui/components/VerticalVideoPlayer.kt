package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.ChispaCatalogSeed
import com.example.data.ChispaMediaCache
import com.example.data.ChispaTelemetry
import com.example.model.Episode
import com.example.model.Series
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.NoirSurfaceGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class VerticalVideoItem(
    val series: Series,
    val episode: Episode,
    val isUnlocked: Boolean,
    val coinCost: Long
)

@OptIn(UnstableApi::class)
@Composable
fun VerticalVideoPlayer(
    items: List<VerticalVideoItem>,
    activeIndex: Int,
    isPlaying: Boolean,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    playbackSpeed: Float,
    volume: Float,
    isMuted: Boolean,
    isFullscreen: Boolean,
    showSubtitles: Boolean,
    showEndCard: Boolean,
    playerError: String?,
    coinBalance: Long,
    rewardedAdsRemainingToday: Int,
    videoQuality: String = "Auto",
    preferredLanguage: String = "Auto",
    isPreviewMode: Boolean = false,
    showSeriesInfoAction: Boolean = true,
    isInMyList: (String) -> Boolean = { false },
    isSeriesLiked: (String) -> Boolean = { false },
    onSelectPage: (index: Int, item: VerticalVideoItem) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSetPlaying: (Boolean) -> Unit,
    onSeekTo: (Int) -> Unit,
    onTick: (Int) -> Unit,
    onCyclePlaybackSpeed: () -> Unit,
    onSelectVideoQuality: (String) -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onToggleMyList: (String) -> Unit = {},
    onToggleLike: (String) -> Unit = {},
    onShareSeries: (Series) -> Unit = {},
    onOpenSeriesInfo: (Series) -> Unit = {},
    onOpenEpisodesDrawer: () -> Unit,
    onLockedEpisodeClick: (Episode) -> Unit,
    onUnlockWithCoins: (Episode) -> Unit,
    onUnlockWithRewardedAd: (Episode) -> Unit,
    onFinishEpisodeNow: () -> Unit,
    onSetPlayerError: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    endCardOverlay: (@Composable BoxScope.() -> Unit)? = null
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.player_no_videos), color = CrispWhite)
        }
        return
    }

    val safeActiveIndex = activeIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeActiveIndex,
        pageCount = { items.size }
    )
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var controlsVisible by remember { mutableStateOf(true) }
    var showVolumePanel by remember { mutableStateOf(false) }
    var showQualityPanel by remember { mutableStateOf(false) }
    var showLanguagePanel by remember { mutableStateOf(false) }
    var isSeriesSynopsisExpanded by remember { mutableStateOf(false) }
    var isHoldSpeedBoost by remember { mutableStateOf(false) }
    var isLifecyclePaused by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var activeExoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var lastUnlockedIndex by remember { mutableIntStateOf(safeActiveIndex) }
    var pausedByLockOverlay by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecyclePaused = true
                Lifecycle.Event.ON_RESUME -> isLifecyclePaused = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Track last unlocked page index for returning from a locked episode
    LaunchedEffect(safeActiveIndex, items) {
        if (items.getOrNull(safeActiveIndex)?.isUnlocked == true) {
            lastUnlockedIndex = safeActiveIndex
            pausedByLockOverlay = false
        }
    }

    // Warm next unlocked episode clip into 256 MB LRU disk cache for instant swipe-up playback
    LaunchedEffect(pagerState.currentPage, items) {
        val nextItem = items.getOrNull(pagerState.currentPage + 1)
        if (nextItem != null && nextItem.isUnlocked && nextItem.episode.hasRealVideo) {
            ChispaMediaCache.prefetchVideoClip(context, nextItem.episode.videoUrl)
        }
    }

    // Programmatic sync when ViewModel changes active episode (drawer / autoplay / unlock)
    LaunchedEffect(safeActiveIndex) {
        if (pagerState.currentPage != safeActiveIndex && !pagerState.isScrollInProgress) {
            val targetItem = items.getOrNull(pagerState.currentPage)
            if (targetItem?.isUnlocked == true || items[safeActiveIndex].episode.id == targetItem?.episode?.id) {
                pagerState.animateScrollToPage(safeActiveIndex)
            } else {
                // If user just unlocked a locked page they were viewing, snap/stay seamlessly
                pagerState.scrollToPage(safeActiveIndex)
            }
        }
    }

    // Swipe-to-next / swipe-to-prev sync from user VerticalPager gestures
    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                val target = items.getOrNull(settled) ?: return@collect
                if (!target.isUnlocked) {
                    if (isPlaying) {
                        pausedByLockOverlay = true
                        onSetPlaying(false)
                    }
                    onSelectPage(settled, target)
                } else {
                    if (pausedByLockOverlay) {
                        pausedByLockOverlay = false
                        onSetPlaying(true)
                    }
                    if (settled != safeActiveIndex) {
                        onSelectPage(settled, target)
                    }
                }
            }
    }

    val displayedItem = items.getOrNull(pagerState.currentPage) ?: items[safeActiveIndex]
    val effectiveSpeed = if (isHoldSpeedBoost) 2.0f else playbackSpeed
    val effectiveVolume = if (isMuted) 0f else volume.coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("vertical_player_screen"),
        contentAlignment = Alignment.Center
    ) {
        val stageModifier = if (isFullscreen || maxWidth <= 540.dp) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxHeight()
                .aspectRatio(9f / 16f)
                .widthIn(max = 460.dp)
                .clip(MaterialTheme.shapes.large)
        }

        Box(
            modifier = stageModifier
                .background(ObsidianBg)
                .testTag("vertical_video_player")
        ) {
            // VerticalPager enables true DramaBox swipe-to-next / swipe-to-prev video navigation
            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = !showEndCard,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("vertical_video_pager")
            ) { page ->
                val item = items[page]
                val series = item.series
                val episode = item.episode
                val isCurrentPage = pagerState.currentPage == page && !pagerState.isScrollInProgress
                val canPlayVideo = isCurrentPage && item.isUnlocked && !showEndCard && !isLifecyclePaused

                val cues = remember(episode.id, episode.subtitlesJson) {
                    ChispaCatalogSeed.parseCues(episode.subtitlesJson)
                }
                val activeCue = remember(cues, currentPositionSeconds, isCurrentPage) {
                    if (!isCurrentPage) null
                    else cues.firstOrNull { currentPositionSeconds in it.startSecond until it.endSecond }
                        ?: cues.lastOrNull()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(episode.id, item.isUnlocked) {
                            detectTapGestures(
                                onPress = {
                                    try {
                                        awaitRelease()
                                    } finally {
                                        isHoldSpeedBoost = false
                                    }
                                },
                                onTap = {
                                    if (item.isUnlocked && !showEndCard) {
                                        if (showVolumePanel || showQualityPanel || showLanguagePanel) {
                                            showVolumePanel = false
                                            showQualityPanel = false
                                            showLanguagePanel = false
                                        } else {
                                            controlsVisible = !controlsVisible
                                        }
                                    }
                                },
                                onDoubleTap = {
                                    if (item.isUnlocked && !showEndCard) {
                                        onTogglePlayPause()
                                    }
                                },
                                onLongPress = {
                                    if (item.isUnlocked && !showEndCard) {
                                        isHoldSpeedBoost = true
                                    }
                                }
                            )
                        }
                ) {
                    if (episode.hasRealVideo && item.isUnlocked) {
                        val trackSelector = remember(episode.id) { DefaultTrackSelector(context) }
                        LaunchedEffect(trackSelector, videoQuality, preferredLanguage) {
                            val builder = trackSelector.buildUponParameters()
                            when (videoQuality) {
                                "1080p" -> builder.setMaxVideoSize(1920, 1080)
                                "720p" -> builder.setMaxVideoSize(1280, 720)
                                "480p" -> builder.setMaxVideoSize(854, 480)
                                else -> builder.clearVideoSizeConstraints()
                            }
                            val langCode = when (preferredLanguage) {
                                "Español" -> "es"
                                "English" -> "en"
                                "Português" -> "pt"
                                else -> null
                            }
                            builder.setPreferredAudioLanguage(langCode)
                            builder.setPreferredTextLanguage(langCode)
                            trackSelector.setParameters(builder)
                        }
                        val pagePlayer = remember(episode.id, episode.videoUrl, trackSelector) {
                            ChispaMediaCache.buildExoPlayer(context, trackSelector)
                                .apply {
                                    setMediaItem(MediaItem.fromUri(Uri.parse(episode.videoUrl)))
                                    prepare()
                                }
                        }

                        DisposableEffect(pagePlayer, isCurrentPage) {
                            if (isCurrentPage) {
                                activeExoPlayer = pagePlayer
                                val listener = object : Player.Listener {
                                    override fun onPlaybackStateChanged(playbackState: Int) {
                                        isBuffering = playbackState == Player.STATE_BUFFERING
                                        if (playbackState == Player.STATE_ENDED) {
                                            onFinishEpisodeNow()
                                        }
                                    }

                                    override fun onPlayerError(error: PlaybackException) {
                                        isBuffering = false
                                        ChispaTelemetry.recordNonFatal("vertical_player", error.errorCodeName, error)
                                        onSetPlayerError(
                                            context.getString(
                                                R.string.player_cdn_error,
                                                error.localizedMessage ?: error.errorCodeName
                                            )
                                        )
                                    }
                                }
                                pagePlayer.addListener(listener)
                                if (currentPositionSeconds > 0) {
                                    pagePlayer.seekTo(currentPositionSeconds * 1000L)
                                }
                                onDispose {
                                    pagePlayer.removeListener(listener)
                                    if (activeExoPlayer === pagePlayer) {
                                        activeExoPlayer = null
                                    }
                                }
                            } else {
                                onDispose { }
                            }
                        }

                        DisposableEffect(pagePlayer) {
                            onDispose {
                                pagePlayer.release()
                            }
                        }

                        LaunchedEffect(pagePlayer, canPlayVideo, isPlaying, isCurrentPage, effectiveVolume, effectiveSpeed) {
                            pagePlayer.volume = if (isCurrentPage) effectiveVolume else 0f
                            pagePlayer.setPlaybackSpeed(effectiveSpeed)
                            pagePlayer.playWhenReady = canPlayVideo && isPlaying
                        }

                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    player = pagePlayer
                                }
                            },
                            update = { view ->
                                if (view.player !== pagePlayer) {
                                    view.player = pagePlayer
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // Honest visual stage when episode has pending CDN video or is locked
                        SeriesPosterImage(
                            series = series,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (item.isUnlocked) 0.45f else 0.30f)
                        )
                    }

                    // Cinematic top & bottom legibility scrims
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(ObsidianBg.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.58f)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        ObsidianBg.copy(alpha = 0.72f),
                                        ObsidianBg.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )

                    // Pending CDN video notice for episodes without HTTPS video yet
                    if (!episode.hasRealVideo && item.isUnlocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 72.dp, bottom = 230.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = NoirSurfaceGlass,
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .padding(horizontal = 24.dp)
                                    .then(
                                        if (pagerState.currentPage == page) {
                                            Modifier.testTag("pending_video_notice")
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.VideocamOff,
                                            contentDescription = null,
                                            tint = AmberWarning,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.player_pending_video_badge),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AmberWarning,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (activeCue != null && activeCue.sceneLabel.isNotBlank()) {
                                        Text(
                                            text = activeCue.sceneLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CrispWhite,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.player_pending_video_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // Active ticker for both Media3 ExoPlayer and scene/subtitle mode
                    if (isCurrentPage && item.isUnlocked) {
                        LaunchedEffect(episode.id, isPlaying, showEndCard, episode.hasRealVideo, effectiveSpeed) {
                            val tickDelay = (1000f / effectiveSpeed).toLong().coerceIn(350L, 1400L)
                            while (isPlaying && !showEndCard && !isLifecyclePaused) {
                                delay(tickDelay)
                                val exo = activeExoPlayer
                                if (episode.hasRealVideo && exo != null) {
                                    if (exo.currentPosition > 0L || exo.playbackState == Player.STATE_READY) {
                                        onTick((exo.currentPosition / 1000L).toInt())
                                    }
                                } else {
                                    onTick(currentPositionSeconds + 1)
                                }
                            }
                        }
                    }

                    // Buffering & Error States
                    if (isCurrentPage && isBuffering) {
                        CircularProgressIndicator(
                            color = ChispaRed,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .testTag("player_loading_indicator")
                        )
                    }
                    if (isCurrentPage && playerError != null) {
                        Surface(
                            color = NoirSurface,
                            border = BorderStroke(1.dp, CrimsonError),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(32.dp))
                                Text(playerError, color = CrispWhite, textAlign = TextAlign.Center)
                                Button(
                                    onClick = {
                                        onSetPlayerError(null)
                                        activeExoPlayer?.prepare()
                                        onSetPlaying(true)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
                                ) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }

                    // Inline DramaBox Locked Episode Overlay (when user swipes or skips onto a locked episode)
                    if (!item.isUnlocked) {
                        val isActivePage = pagerState.currentPage == page
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBg.copy(alpha = 0.88f))
                                .then(
                                    if (isActivePage) {
                                        Modifier.testTag("player_inline_locked_overlay")
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.7f)),
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = VipGold, modifier = Modifier.size(38.dp))
                                    Text(
                                        text = stringResource(R.string.player_locked_episode_title, episode.episodeNumber),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = VipGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "«${episode.title}»",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispWhite,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = stringResource(R.string.player_locked_wallet_summary, coinBalance, item.coinCost),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverMuted,
                                        textAlign = TextAlign.Center
                                    )

                                    Button(
                                        onClick = {
                                            if (coinBalance >= item.coinCost) {
                                                onUnlockWithCoins(episode)
                                            } else {
                                                onLockedEpisodeClick(episode)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = NoirSurface),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .then(
                                                if (isActivePage) {
                                                    Modifier.testTag("inline_unlock_coins_button")
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (coinBalance >= item.coinCost) {
                                                stringResource(R.string.paywall_unlock_coins, item.coinCost)
                                            } else {
                                                stringResource(R.string.player_get_coins_needed, item.coinCost)
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (rewardedAdsRemainingToday > 0) {
                                        OutlinedButton(
                                            onClick = { onUnlockWithRewardedAd(episode) },
                                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .then(
                                                    if (isActivePage) {
                                                        Modifier.testTag("inline_unlock_ad_button")
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            Text(stringResource(R.string.player_watch_free_ad_today, rewardedAdsRemainingToday), color = AmberWarning)
                                        }
                                    }

                                    Button(
                                        onClick = { onLockedEpisodeClick(episode) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.player_go_vip_unlimited), fontWeight = FontWeight.Bold)
                                    }

                                    TextButton(
                                        onClick = {
                                            val fallback = lastUnlockedIndex.coerceIn(0, items.lastIndex)
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(fallback)
                                            }
                                        }
                                    ) {
                                        Text(stringResource(R.string.player_return_previous_ep), color = SilverMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2x Hold Speed Boost Pill
            if (isHoldSpeedBoost) {
                Surface(
                    color = ChispaRed.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                        .testTag("player_speed_boost_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(16.dp))
                        Text(
                            stringResource(R.string.player_speed_boost_2x),
                            style = MaterialTheme.typography.labelLarge,
                            color = CrispWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Preview Mode Pill for AI Series Studio
            if (isPreviewMode) {
                Surface(
                    color = VipGoldDark,
                    border = BorderStroke(1.dp, VipGold),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 60.dp)
                        .testTag("player_studio_preview_badge")
                ) {
                    Text(
                        text = stringResource(R.string.player_studio_preview_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = VipGold,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Top Player Bar
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_back_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(NoirSurfaceGlass),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = CrispWhite)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayedItem.series.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ep. ${displayedItem.episode.episodeNumber} · ${displayedItem.episode.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        val langBadge = when (preferredLanguage) {
                            "Español" -> "ES"
                            "English" -> "EN"
                            "Português" -> "PT"
                            else -> "AUTO"
                        }
                        Surface(
                            color = NoirSurfaceGlass,
                            border = BorderStroke(1.dp, if (preferredLanguage != "Auto") VipGold else NoirBorder),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    showVolumePanel = false
                                    showQualityPanel = false
                                    showLanguagePanel = !showLanguagePanel
                                }
                                .testTag("player_language_button")
                        ) {
                            Text(
                                text = langBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (preferredLanguage != "Auto") VipGold else CrispWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            color = NoirSurfaceGlass,
                            border = BorderStroke(1.dp, if (videoQuality != "Auto") VipGold else NoirBorder),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    showVolumePanel = false
                                    showLanguagePanel = false
                                    showQualityPanel = !showQualityPanel
                                }
                                .testTag("player_quality_button")
                        ) {
                            Text(
                                text = videoQuality,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (videoQuality != "Auto") VipGold else CrispWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            )
                        }
                        val speedLabel = if (playbackSpeed % 1f == 0f) {
                            "${playbackSpeed.toInt()}x"
                        } else {
                            "${playbackSpeed}x"
                        }
                        Surface(
                            color = NoirSurfaceGlass,
                            border = BorderStroke(1.dp, if (playbackSpeed != 1.0f) VipGold else NoirBorder),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onCyclePlaybackSpeed)
                                .testTag("player_speed_button")
                        ) {
                            Text(
                                text = speedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (playbackSpeed != 1.0f) VipGold else CrispWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleSubtitles,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_subtitles_toggle")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(NoirSurfaceGlass),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (showSubtitles) Icons.Filled.ClosedCaption else Icons.Filled.ClosedCaptionOff,
                                    contentDescription = stringResource(R.string.player_toggle_subtitles_cd),
                                    tint = if (showSubtitles) VipGold else SilverMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_mute_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(NoirSurfaceGlass),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        isMuted || volume <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                                        volume < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                                        else -> Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = if (isMuted) {
                                        stringResource(R.string.player_unmute_cd)
                                    } else {
                                        stringResource(R.string.player_mute_cd)
                                    },
                                    tint = CrispWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_fullscreen_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(NoirSurfaceGlass),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = stringResource(R.string.player_fullscreen_cd),
                                    tint = CrispWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Glassmorphic Video Quality Selector (Media3 DefaultTrackSelector)
            AnimatedVisibility(
                visible = controlsVisible && showQualityPanel && displayedItem.isUnlocked && !showEndCard,
                enter = fadeIn(spring()),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 16.dp)
            ) {
                Surface(
                    color = NoirSurfaceGlass,
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .width(170.dp)
                        .testTag("player_quality_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.player_video_quality_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = SilverMuted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        listOf("Auto", "1080p", "720p", "480p").forEach { quality ->
                            val selected = videoQuality == quality
                            Surface(
                                color = if (selected) ChispaRed.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectVideoQuality(quality)
                                        showQualityPanel = false
                                    }
                                    .testTag("player_quality_option_$quality")
                            ) {
                                Text(
                                    text = if (quality == "Auto") stringResource(R.string.player_quality_auto_adaptive) else quality,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) VipGold else CrispWhite,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Glassmorphic Audio & Subtitle Language Selector
            AnimatedVisibility(
                visible = controlsVisible && showLanguagePanel && displayedItem.isUnlocked && !showEndCard,
                enter = fadeIn(spring()),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 16.dp)
            ) {
                Surface(
                    color = NoirSurfaceGlass,
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .width(190.dp)
                        .testTag("player_language_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.player_language_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = SilverMuted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        listOf("Auto", "Español", "English", "Português").forEach { language ->
                            val selected = preferredLanguage == language
                            Surface(
                                color = if (selected) ChispaRed.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onSelectLanguage(language)
                                        showLanguagePanel = false
                                    }
                                    .testTag("player_language_option_$language")
                            ) {
                                Text(
                                    text = if (language == "Auto") stringResource(R.string.player_language_auto) else language,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) VipGold else CrispWhite,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Glassmorphic Volume HUD Control
            AnimatedVisibility(
                visible = controlsVisible && showVolumePanel && displayedItem.isUnlocked && !showEndCard,
                enter = fadeIn(spring()),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 16.dp)
            ) {
                Surface(
                    color = NoirSurfaceGlass,
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .width(240.dp)
                        .testTag("player_volume_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMuted || volume <= 0.01f) {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = null,
                                    tint = VipGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.player_volume_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrispWhite
                                )
                            }
                            Text(
                                text = "${(effectiveVolume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = VipGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("player_volume_percent_text")
                            )
                        }
                        Slider(
                            value = effectiveVolume,
                            onValueChange = { newVal ->
                                activeExoPlayer?.volume = newVal
                                onVolumeChange(newVal)
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = VipGold,
                                activeTrackColor = VipGold,
                                inactiveTrackColor = NoirBorder
                            ),
                            modifier = Modifier.testTag("player_volume_slider")
                        )
                    }
                }
            }

            // Bottom Layer: Custom Series Info Overlay + Right Social Rail + Subtitles + Transport Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val activeSeries = displayedItem.series
                val activeEp = displayedItem.episode
                val activeLiked = isSeriesLiked(activeSeries.id)
                val activeInList = isInMyList(activeSeries.id)
                val cues = remember(activeEp.id, activeEp.subtitlesJson) {
                    ChispaCatalogSeed.parseCues(activeEp.subtitlesJson)
                }
                val activeCue = remember(cues, currentPositionSeconds) {
                    cues.firstOrNull { currentPositionSeconds in it.startSecond until it.endSecond }
                        ?: cues.lastOrNull()
                }

                // Custom Series Information Overlay + Right-Side Vertical Rail
                AnimatedVisibility(
                    visible = controlsVisible && displayedItem.isUnlocked && !showEndCard,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Left: Custom Series Info Card (poster, badges, synopsis, series info button)
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(end = 70.dp)
                                .animateContentSize()
                                .testTag("player_series_info_overlay"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .width(42.dp)
                                        .aspectRatio(9f / 16f)
                                        .then(
                                            if (showSeriesInfoAction) {
                                                Modifier.clickable { onOpenSeriesInfo(activeSeries) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    SeriesPosterImage(series = activeSeries, modifier = Modifier.fillMaxSize())
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ChispaStatusBadge(
                                            text = activeSeries.category,
                                            containerColor = ChispaRed.copy(alpha = 0.9f),
                                            contentColor = CrispWhite
                                        )
                                        ChispaStatusBadge(
                                            text = "Ep. ${activeEp.episodeNumber}/${items.size}",
                                            containerColor = NoirSurfaceGlass,
                                            contentColor = VipGold
                                        )
                                    }
                                    Text(
                                        text = activeSeries.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val synopsis = activeEp.description.ifBlank { activeSeries.description }
                            if (synopsis.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isSeriesSynopsisExpanded = !isSeriesSynopsisExpanded },
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = synopsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverMuted,
                                        maxLines = if (isSeriesSynopsisExpanded) 5 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (isSeriesSynopsisExpanded) {
                                            Icons.Filled.ExpandLess
                                        } else {
                                            Icons.Filled.ExpandMore
                                        },
                                        contentDescription = if (isSeriesSynopsisExpanded) {
                                            stringResource(R.string.player_collapse_synopsis_cd)
                                        } else {
                                            stringResource(R.string.player_expand_synopsis_cd)
                                        },
                                        tint = SilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (showSeriesInfoAction) {
                                Surface(
                                    color = NoirSurfaceGlass,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, NoirBorder),
                                    modifier = Modifier
                                        .clickable { onOpenSeriesInfo(activeSeries) }
                                        .testTag("player_open_series_info_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Filled.Info, contentDescription = null, tint = VipGold, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = stringResource(R.string.player_series_info_button),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrispWhite,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // Right: Vertical Social & Volume Action Rail
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .testTag("player_side_action_rail"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PlayerSideRailAction(
                                icon = if (activeLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                tint = if (activeLiked) ChispaRed else CrispWhite,
                                label = activeSeries.likesCount.coerceAtLeast(0L).toString(),
                                contentDescription = if (activeLiked) {
                                    stringResource(R.string.player_unlike_cd)
                                } else {
                                    stringResource(R.string.player_like_cd)
                                },
                                testTag = "player_like_button",
                                labelTestTag = "player_likes_count_text",
                                onClick = { onToggleLike(activeSeries.id) }
                            )
                            PlayerSideRailAction(
                                icon = if (activeInList) Icons.Filled.BookmarkAdded else Icons.Filled.Add,
                                tint = if (activeInList) VipGold else CrispWhite,
                                label = stringResource(R.string.player_mylist_label),
                                contentDescription = if (activeInList) {
                                    stringResource(R.string.player_in_mylist_cd)
                                } else {
                                    stringResource(R.string.player_add_mylist_cd)
                                },
                                testTag = "player_mylist_button",
                                onClick = { onToggleMyList(activeSeries.id) }
                            )
                            PlayerSideRailAction(
                                icon = if (isMuted || volume <= 0.01f) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                tint = if (showVolumePanel) VipGold else CrispWhite,
                                label = "${(effectiveVolume * 100).toInt()}%",
                                contentDescription = stringResource(R.string.player_volume_control_cd),
                                testTag = "player_volume_panel_button",
                                onClick = {
                                    showQualityPanel = false
                                    showLanguagePanel = false
                                    showVolumePanel = !showVolumePanel
                                }
                            )
                            PlayerSideRailAction(
                                icon = Icons.Filled.Share,
                                tint = CrispWhite,
                                label = stringResource(R.string.action_send),
                                contentDescription = stringResource(R.string.player_share_series_cd),
                                testTag = "player_share_button",
                                onClick = { onShareSeries(activeSeries) }
                            )
                        }
                    }
                }

                // Synchronized Character-Colored Subtitles
                if (showSubtitles && activeCue != null && !showEndCard && displayedItem.isUnlocked) {
                    val speakerColor = speakerColorFor(activeCue.speakerColorKey)
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.84f),
                        border = BorderStroke(1.dp, speakerColor.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_subtitle_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = activeCue.speaker.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = speakerColor,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = activeCue.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = CrispWhite
                            )
                        }
                    }
                }

                // Timeline & Transport Bar
                AnimatedVisibility(
                    visible = controlsVisible && displayedItem.isUnlocked,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column {
                            Slider(
                                value = currentPositionSeconds.toFloat(),
                                onValueChange = { newVal ->
                                    val sec = newVal.toInt()
                                    activeExoPlayer?.seekTo(sec * 1000L)
                                    onSeekTo(sec)
                                },
                                valueRange = 0f..durationSeconds.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = ChispaRed,
                                    activeTrackColor = ChispaRed,
                                    inactiveTrackColor = NoirBorder
                                ),
                                modifier = Modifier.testTag("player_seek_slider")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatDuration(currentPositionSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted
                                )
                                Text(
                                    text = stringResource(R.string.player_gestures_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = formatDuration(durationSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val hasPrev = pagerState.currentPage > 0
                                val hasNext = pagerState.currentPage < items.lastIndex
                                IconButton(
                                    onClick = {
                                        if (hasPrev) {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                            }
                                        }
                                    },
                                    enabled = hasPrev,
                                    modifier = Modifier.testTag("player_prev_episode_button")
                                ) {
                                    Icon(
                                        Icons.Filled.SkipPrevious,
                                        contentDescription = stringResource(R.string.player_prev_episode_cd),
                                        tint = if (hasPrev) CrispWhite else SilverMuted.copy(alpha = 0.35f)
                                    )
                                }

                                Surface(
                                    color = ChispaRed,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clickable(onClick = onTogglePlayPause)
                                        .testTag("player_play_pause_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlaying) {
                                                stringResource(R.string.player_pause_cd)
                                            } else {
                                                stringResource(R.string.player_play_cd)
                                            },
                                            tint = CrispWhite,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        if (hasNext) {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                            }
                                        }
                                    },
                                    enabled = hasNext,
                                    modifier = Modifier.testTag("player_next_episode_button")
                                ) {
                                    Icon(
                                        Icons.Filled.SkipNext,
                                        contentDescription = stringResource(R.string.player_next_episode_cd),
                                        tint = if (hasNext) CrispWhite else SilverMuted.copy(alpha = 0.35f)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = onFinishEpisodeNow,
                                    modifier = Modifier.testTag("player_complete_episode_button")
                                ) {
                                    Text(stringResource(R.string.player_finish_episode), color = SilverMuted)
                                }
                                OutlinedButton(
                                    onClick = onOpenEpisodesDrawer,
                                    border = BorderStroke(1.dp, NoirBorder),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("player_episodes_drawer_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.player_episodes_count, items.size), color = CrispWhite)
                                }
                            }
                        }
                    }
                }
            }

            // Optional End Card Slot (3s Autoplay Countdown / Series Finale)
            if (showEndCard && endCardOverlay != null) {
                endCardOverlay()
            }
        }
    }
}

@Composable
private fun PlayerSideRailAction(
    icon: ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    testTag: String,
    labelTestTag: String? = null,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            color = NoirSurfaceGlass,
            shape = CircleShape,
            border = BorderStroke(1.dp, NoirBorder),
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CrispWhite,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = if (labelTestTag != null) Modifier.testTag(labelTestTag) else Modifier
        )
    }
}
