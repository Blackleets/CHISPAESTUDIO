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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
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
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.example.model.WatchProgress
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
import kotlin.math.abs
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun ParaTiExoFeed(
    seriesList: List<Series>,
    episodes: List<Episode>,
    myListIds: Set<String>,
    likedSeriesIds: Set<String>,
    progressByEpisode: Map<String, WatchProgress>,
    isFeedActive: Boolean = true,
    isEpisodeUnlocked: (Episode) -> Boolean = { !it.premium },
    videoQuality: String = "Auto",
    showSubtitles: Boolean = true,
    playbackSpeed: Float = 1.0f,
    onSelectVideoQuality: (String) -> Unit = {},
    onToggleSubtitles: () -> Unit = {},
    onCyclePlaybackSpeed: () -> Unit = {},
    onOpenSeries: (Series) -> Unit,
    onStartOrContinue: (Series, Long, Int?) -> Unit,
    onLockedEpisodeClick: (Episode) -> Unit = {},
    onProgressUpdate: (Series, Episode, Int) -> Unit = { _, _, _ -> },
    onToggleMyList: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onShareSeries: (Series) -> Unit,
    modifier: Modifier = Modifier
) {
    if (seriesList.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.para_ti_no_series),
                color = SilverMuted,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { seriesList.size })

    var isLifecyclePaused by remember { mutableStateOf(false) }
    var isFeedMuted by remember { mutableStateOf(true) }
    var feedVolume by remember { mutableFloatStateOf(0.85f) }
    var isFeedPlaying by remember { mutableStateOf(true) }
    var localQuality by remember(videoQuality) { mutableStateOf(videoQuality) }
    var localShowSubtitles by remember(showSubtitles) { mutableStateOf(showSubtitles) }
    var localSpeed by remember(playbackSpeed) { mutableFloatStateOf(playbackSpeed) }
    var showQualityPanel by remember { mutableStateOf(false) }
    var showVolumePanel by remember { mutableStateOf(false) }

    val selectedEpisodeNumBySeries = remember { mutableStateMapOf<String, Long>() }
    val positionSecByEpisodeId = remember { mutableStateMapOf<String, Int>() }
    val errorByEpisodeId = remember { mutableStateMapOf<String, String?>() }
    val bufferingByEpisodeId = remember { mutableStateMapOf<String, Boolean>() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecyclePaused = true
                Lifecycle.Event.ON_RESUME -> isLifecyclePaused = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Close floating HUD popups when swiping pages & prefetch next page clip
    LaunchedEffect(pagerState.currentPage, seriesList, episodes) {
        showQualityPanel = false
        showVolumePanel = false
        isFeedPlaying = true
        val nextSeries = seriesList.getOrNull(pagerState.currentPage + 1)
        if (nextSeries != null && nextSeries.isPlayable) {
            val nextEp = episodes
                .filter { it.seriesId == nextSeries.id && it.hasRealVideo }
                .minByOrNull { it.episodeNumber }
            if (nextEp != null && isEpisodeUnlocked(nextEp)) {
                ChispaMediaCache.prefetchVideoClip(context, nextEp.videoUrl)
            }
        }
    }

    val effectiveVolume = if (isFeedMuted) 0f else feedVolume.coerceIn(0f, 1f)

    VerticalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = modifier
            .fillMaxSize()
            .testTag("para_ti_vertical_pager")
    ) { page ->
        val series = seriesList[page]
        val seriesEpisodes = remember(episodes, series.id) {
            episodes.filter { it.seriesId == series.id }.sortedBy { it.episodeNumber }
        }
        val resumeProgress = remember(progressByEpisode, series.id) {
            progressByEpisode.values
                .filter { it.seriesId == series.id }
                .maxByOrNull { it.episodeNumber }
        }
        val initialEpisodeNumber = remember(series.id) {
            when {
                resumeProgress != null && !resumeProgress.completed -> resumeProgress.episodeNumber
                resumeProgress != null && resumeProgress.completed && resumeProgress.episodeNumber < series.episodeCount ->
                    resumeProgress.episodeNumber + 1L
                else -> 1L
            }
        }
        val activeEpNumber = selectedEpisodeNumBySeries[series.id] ?: initialEpisodeNumber
        val activeEpisode = seriesEpisodes.firstOrNull { it.episodeNumber == activeEpNumber }
            ?: seriesEpisodes.firstOrNull()
        val isTargetUnlocked = activeEpisode?.let { isEpisodeUnlocked(it) } ?: false
        val hasRealVideo = activeEpisode?.hasRealVideo == true && isTargetUnlocked
        val hasPlayableScenes = activeEpisode?.hasPlayableContent == true && isTargetUnlocked

        val isNearCurrent = abs(pagerState.currentPage - page) <= 1
        val isActivePage = pagerState.currentPage == page && !pagerState.isScrollInProgress
        val shouldPlayPage = isActivePage && isFeedActive && !isLifecyclePaused && isFeedPlaying && series.isPlayable

        val initialSavedSecond = remember(activeEpisode?.id, resumeProgress) {
            val ep = activeEpisode ?: return@remember 0
            val saved = progressByEpisode[ep.id]?.let { prog ->
                if (prog.completed || prog.progressSeconds >= ep.durationSeconds) 0 else prog.progressSeconds.toInt()
            } ?: 0
            saved
        }
        val epDurationSec = (activeEpisode?.durationSeconds?.toInt() ?: 90).coerceAtLeast(1)
        val currentSec = activeEpisode?.let { ep ->
            positionSecByEpisodeId[ep.id] ?: initialSavedSecond
        } ?: 0

        val inMyList = series.id in myListIds
        val isLiked = series.id in likedSeriesIds
        val completedCount = progressByEpisode.values.count { it.seriesId == series.id && it.completed }
        val totalEpisodes = series.episodeCount.coerceAtLeast(seriesEpisodes.size.toLong())

        var synopsisExpanded by remember(series.id) { mutableStateOf(false) }

        val cues = remember(activeEpisode?.id, activeEpisode?.subtitlesJson) {
            activeEpisode?.let { ChispaCatalogSeed.parseCues(it.subtitlesJson) }.orEmpty()
        }
        val activeCue = remember(cues, currentSec) {
            cues.firstOrNull { currentSec in it.startSecond until it.endSecond }
                ?: cues.lastOrNull()
        }

        var pageExoPlayer by remember(series.id) { mutableStateOf<ExoPlayer?>(null) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .clickable { onOpenSeries(series) }
                .testTag("para_ti_card_${series.id}"),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val isWide = maxWidth > 540.dp
                Box(
                    modifier = if (isWide) {
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f)
                            .widthIn(max = 460.dp)
                            .padding(vertical = 10.dp)
                            .clip(MaterialTheme.shapes.large)
                    } else {
                        Modifier.fillMaxSize()
                    }
                ) {
                    // Base visual artwork layer (always visible underneath or when pending video)
                    SeriesPosterImage(
                        series = series,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (hasRealVideo) 1f else if (series.isPlayable) 0.56f else 0.85f)
                    )

                    // Real Media3 ExoPlayer stage for episodes with valid HTTPS / content:// video
                    if (isNearCurrent && hasRealVideo) {
                        val trackSelector = remember(activeEpisode.id) {
                            DefaultTrackSelector(context)
                        }
                        LaunchedEffect(trackSelector, localQuality) {
                            val builder = trackSelector.buildUponParameters()
                            when (localQuality) {
                                "1080p" -> builder.setMaxVideoSize(1920, 1080)
                                "720p" -> builder.setMaxVideoSize(1280, 720)
                                "480p" -> builder.setMaxVideoSize(854, 480)
                                else -> builder.clearVideoSizeConstraints()
                            }
                            trackSelector.setParameters(builder)
                        }

                        val exoPlayer = remember(activeEpisode.id, activeEpisode.videoUrl, trackSelector) {
                            ChispaMediaCache.buildExoPlayer(context, trackSelector)
                                .apply {
                                    setMediaItem(MediaItem.fromUri(Uri.parse(activeEpisode.videoUrl)))
                                    prepare()
                                    if (initialSavedSecond > 0) {
                                        seekTo(initialSavedSecond * 1000L)
                                    }
                                }
                        }

                        DisposableEffect(exoPlayer, activeEpisode.id) {
                            pageExoPlayer = exoPlayer
                            errorByEpisodeId[activeEpisode.id] = null
                            val listener = object : Player.Listener {
                                override fun onPlaybackStateChanged(playbackState: Int) {
                                    bufferingByEpisodeId[activeEpisode.id] = playbackState == Player.STATE_BUFFERING
                                    if (playbackState == Player.STATE_ENDED && isActivePage) {
                                        val nextEp = seriesEpisodes.firstOrNull {
                                            it.episodeNumber == activeEpisode.episodeNumber + 1L
                                        }
                                        if (nextEp != null && isEpisodeUnlocked(nextEp) && nextEp.hasPlayableContent) {
                                            selectedEpisodeNumBySeries[series.id] = nextEp.episodeNumber
                                            positionSecByEpisodeId[nextEp.id] = 0
                                        } else {
                                            exoPlayer.seekTo(0L)
                                            exoPlayer.playWhenReady = true
                                        }
                                    }
                                }

                                override fun onPlayerError(error: PlaybackException) {
                                    bufferingByEpisodeId[activeEpisode.id] = false
                                    ChispaTelemetry.recordNonFatal("para_ti_player", error.errorCodeName, error)
                                    errorByEpisodeId[activeEpisode.id] = context.getString(
                                        R.string.player_cdn_error,
                                        error.localizedMessage ?: error.errorCodeName
                                    )
                                }
                            }
                            exoPlayer.addListener(listener)
                            onDispose {
                                exoPlayer.removeListener(listener)
                                bufferingByEpisodeId.remove(activeEpisode.id)
                                if (pageExoPlayer === exoPlayer) pageExoPlayer = null
                                exoPlayer.release()
                            }
                        }

                        LaunchedEffect(exoPlayer, shouldPlayPage, effectiveVolume, localSpeed) {
                            exoPlayer.volume = if (isActivePage) effectiveVolume else 0f
                            exoPlayer.setPlaybackSpeed(localSpeed.coerceIn(0.75f, 2.0f))
                            exoPlayer.playWhenReady = shouldPlayPage
                        }

                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    keepScreenOn = shouldPlayPage
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    player = exoPlayer
                                }
                            },
                            update = { view ->
                                if (view.player !== exoPlayer) {
                                    view.player = exoPlayer
                                }
                                view.keepScreenOn = shouldPlayPage
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Position sync & scene ticker when page is active
                    if (isActivePage && activeEpisode != null && series.isPlayable && isTargetUnlocked) {
                        LaunchedEffect(activeEpisode.id, shouldPlayPage, hasRealVideo, localSpeed) {
                            val tickMs = if (hasRealVideo) 450L else (1000f / localSpeed).toLong().coerceIn(400L, 1400L)
                            var elapsedTicks = 0
                            while (shouldPlayPage) {
                                delay(tickMs)
                                elapsedTicks++
                                val exo = pageExoPlayer
                                val livePos = if (hasRealVideo && exo != null) {
                                    val rawSec = (exo.currentPosition / 1000L).toInt().coerceIn(0, epDurationSec)
                                    if (rawSec > 0 || exo.playbackState == Player.STATE_READY) {
                                        rawSec
                                    } else {
                                        positionSecByEpisodeId[activeEpisode.id] ?: initialSavedSecond
                                    }
                                } else {
                                    val prev = positionSecByEpisodeId[activeEpisode.id] ?: initialSavedSecond
                                    val next = prev + 1
                                    if (next > epDurationSec) 0 else next
                                }
                                positionSecByEpisodeId[activeEpisode.id] = livePos
                                if (elapsedTicks >= 10 && livePos > 0 && livePos % 5 == 0) {
                                    onProgressUpdate(series, activeEpisode, livePos)
                                }
                            }
                        }
                    }

                    // Top and bottom gradient scrims for legibility
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(128.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(ObsidianBg.copy(alpha = 0.84f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.68f)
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

                    // Top Media3 HUD Bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Playback mode & active episode badge
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val badgeText = when {
                                !series.isPlayable -> stringResource(R.string.para_ti_badge_upcoming)
                                !isTargetUnlocked -> stringResource(R.string.para_ti_badge_locked)
                                hasRealVideo && !shouldPlayPage -> stringResource(R.string.para_ti_badge_paused)
                                hasRealVideo -> stringResource(R.string.para_ti_badge_exoplayer)
                                else -> stringResource(R.string.para_ti_badge_scenes)
                            }
                            ChispaStatusBadge(
                                text = badgeText,
                                containerColor = when {
                                    !series.isPlayable -> VipGoldDark
                                    hasRealVideo -> EmeraldSuccess.copy(alpha = 0.25f)
                                    else -> NoirSurfaceGlass
                                },
                                contentColor = when {
                                    !series.isPlayable -> VipGold
                                    hasRealVideo -> EmeraldSuccess
                                    else -> AmberWarning
                                }
                            )
                            if (activeEpisode != null && series.isPlayable) {
                                Surface(
                                    color = NoirSurfaceGlass,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, NoirBorder)
                                ) {
                                    Text(
                                        text = "Ep. ${activeEpisode.episodeNumber}/$totalEpisodes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Right: Quality, CC, Sound/Mute, Page Index
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (series.isPlayable) {
                                Surface(
                                    color = NoirSurfaceGlass,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (localQuality != "Auto") VipGold else NoirBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            showVolumePanel = false
                                            showQualityPanel = !showQualityPanel
                                        }
                                        .testTag("para_ti_quality_${series.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.HighQuality,
                                            contentDescription = stringResource(R.string.para_ti_quality_cd),
                                            tint = if (localQuality != "Auto") VipGold else CrispWhite,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = localQuality,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (localQuality != "Auto") VipGold else CrispWhite,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            localShowSubtitles = !localShowSubtitles
                                            onToggleSubtitles()
                                        }
                                        .testTag("para_ti_cc_${series.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = NoirSurfaceGlass,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, if (localShowSubtitles) VipGold.copy(alpha = 0.6f) else NoirBorder),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (localShowSubtitles) Icons.Filled.ClosedCaption else Icons.Filled.ClosedCaptionOff,
                                                contentDescription = if (localShowSubtitles) {
                                                    stringResource(R.string.para_ti_hide_subtitles_cd)
                                                } else {
                                                    stringResource(R.string.para_ti_show_subtitles_cd)
                                                },
                                                tint = if (localShowSubtitles) VipGold else SilverMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (hasRealVideo || series.isPlayable) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { isFeedMuted = !isFeedMuted }
                                        .testTag("para_ti_mute_${series.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = NoirSurfaceGlass,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, if (!isFeedMuted) VipGold.copy(alpha = 0.6f) else NoirBorder),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = when {
                                                    isFeedMuted || feedVolume <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                                                    feedVolume < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                                                    else -> Icons.AutoMirrored.Filled.VolumeUp
                                                },
                                                contentDescription = if (isFeedMuted) {
                                                    stringResource(R.string.para_ti_unmute_preview_cd)
                                                } else {
                                                    stringResource(R.string.para_ti_mute_preview_cd)
                                                },
                                                tint = CrispWhite,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                color = NoirSurfaceGlass,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, NoirBorder)
                            ) {
                                Text(
                                    text = "${page + 1} / ${seriesList.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrispWhite,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Upper-middle honest notice when episode has no CDN video yet (kept off center so card click hits SeriesDetail cleanly)
                    if (isActivePage && series.isPlayable && activeEpisode != null && !hasRealVideo && hasPlayableScenes) {
                        Surface(
                            color = NoirSurfaceGlass,
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("para_ti_pending_video_badge_${series.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideocamOff,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                val pendingSceneFallback = stringResource(R.string.para_ti_pending_video_scene_fallback)
                                Text(
                                    text = activeCue?.sceneLabel?.ifBlank { pendingSceneFallback }
                                        ?: pendingSceneFallback,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrispWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Buffering & Playback Error overlays for real Media3 streams
                    val isBuffering = activeEpisode?.let { bufferingByEpisodeId[it.id] == true } ?: false
                    if (isActivePage && isBuffering) {
                        CircularProgressIndicator(
                            color = ChispaRed,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .semantics(mergeDescendants = true) {}
                                .testTag("para_ti_buffering_${series.id}")
                        )
                    }

                    val playbackError = activeEpisode?.let { errorByEpisodeId[it.id] }
                    if (isActivePage && playbackError != null) {
                        Surface(
                            color = NoirSurface,
                            border = BorderStroke(1.dp, CrimsonError),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 72.dp, start = 20.dp, end = 20.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("para_ti_error_${series.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CrimsonError)
                                Text(
                                    text = playbackError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                OutlinedButton(
                                    onClick = {
                                        errorByEpisodeId[activeEpisode.id] = null
                                        pageExoPlayer?.prepare()
                                        isFeedPlaying = true
                                    },
                                    border = BorderStroke(1.dp, ChispaRed)
                                ) {
                                    Text(stringResource(R.string.action_retry), color = CrispWhite)
                                }
                            }
                        }
                    }

                    // Expandable Quality selector panel
                    AnimatedVisibility(
                        visible = isActivePage && showQualityPanel && series.isPlayable,
                        enter = fadeIn(spring()),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 60.dp, end = 14.dp)
                    ) {
                        Surface(
                            color = NoirSurfaceGlass,
                            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(172.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("para_ti_quality_panel_${series.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.para_ti_quality_header),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SilverMuted,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                listOf("Auto", "1080p", "720p", "480p").forEach { quality ->
                                    val selected = localQuality == quality
                                    Surface(
                                        color = if (selected) ChispaRed.copy(alpha = 0.28f) else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                localQuality = quality
                                                onSelectVideoQuality(quality)
                                                showQualityPanel = false
                                            }
                                            .testTag("para_ti_quality_opt_$quality")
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

                    // Expandable Volume Slider HUD
                    AnimatedVisibility(
                        visible = isActivePage && showVolumePanel && series.isPlayable,
                        enter = fadeIn(spring()),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 60.dp, end = 14.dp)
                    ) {
                        Surface(
                            color = NoirSurfaceGlass,
                            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(230.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("para_ti_volume_panel_${series.id}")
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
                                    Text(stringResource(R.string.para_ti_volume_header), style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                                    Text(
                                        text = "${(effectiveVolume * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VipGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Slider(
                                    value = effectiveVolume,
                                    onValueChange = { value ->
                                        feedVolume = value.coerceIn(0f, 1f)
                                        isFeedMuted = value <= 0.01f
                                    },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = VipGold,
                                        activeTrackColor = VipGold,
                                        inactiveTrackColor = NoirBorder
                                    ),
                                    modifier = Modifier.testTag("para_ti_volume_slider_${series.id}")
                                )
                            }
                        }
                    }

                    // Bottom Interactive Overlay: Metadata + Social Rail + Subtitles + Transport Scrubber + Primary CTA
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            // Left Info & Quick Episode Chips
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(end = 74.dp)
                                    .animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChispaStatusBadge(
                                        text = series.category,
                                        containerColor = ChispaRed.copy(alpha = 0.92f),
                                        contentColor = CrispWhite
                                    )
                                    val anyRealVideo = seriesEpisodes.any { it.hasRealVideo }
                                    ChispaStatusBadge(
                                        text = when {
                                            !series.isPlayable -> stringResource(R.string.para_ti_upcoming_chip)
                                            anyRealVideo -> stringResource(R.string.para_ti_eps_cdn, totalEpisodes)
                                            else -> stringResource(R.string.para_ti_eps_scenes, totalEpisodes)
                                        },
                                        containerColor = when {
                                            !series.isPlayable -> VipGoldDark
                                            anyRealVideo -> EmeraldSuccess.copy(alpha = 0.24f)
                                            else -> NoirSurfaceElevated
                                        },
                                        contentColor = when {
                                            !series.isPlayable -> VipGold
                                            anyRealVideo -> EmeraldSuccess
                                            else -> CrispWhite
                                        }
                                    )
                                }

                                Text(
                                    text = series.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CrispWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { synopsisExpanded = !synopsisExpanded },
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = series.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverMuted,
                                        maxLines = if (synopsisExpanded) 4 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (synopsisExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (synopsisExpanded) {
                                            stringResource(R.string.player_collapse_synopsis_cd)
                                        } else {
                                            stringResource(R.string.para_ti_expand_synopsis_cd)
                                        },
                                        tint = SilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Quick Episode Selector Strip for instant episode preview on landing
                                if (series.isPlayable && seriesEpisodes.isNotEmpty()) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        contentPadding = PaddingValues(vertical = 2.dp),
                                        modifier = Modifier
                                            .semantics(mergeDescendants = true) {}
                                            .testTag("para_ti_ep_strip_${series.id}")
                                    ) {
                                        items(seriesEpisodes.take(6), key = { it.id }) { ep ->
                                            val unlocked = isEpisodeUnlocked(ep)
                                            val selected = activeEpisode?.id == ep.id
                                            Surface(
                                                color = when {
                                                    selected -> ChispaRed
                                                    unlocked -> NoirSurfaceGlass
                                                    else -> VipGoldDark.copy(alpha = 0.8f)
                                                },
                                                shape = RoundedCornerShape(50),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        selected -> ChispaRed
                                                        unlocked -> NoirBorder
                                                        else -> VipGold.copy(alpha = 0.55f)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .clickable {
                                                        if (unlocked) {
                                                            selectedEpisodeNumBySeries[series.id] = ep.episodeNumber
                                                            isFeedPlaying = true
                                                        } else {
                                                            onLockedEpisodeClick(ep)
                                                        }
                                                    }
                                                    .testTag("para_ti_ep_chip_${series.id}_${ep.episodeNumber}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (!unlocked) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Lock,
                                                            contentDescription = stringResource(R.string.para_ti_locked_ep_cd),
                                                            tint = VipGold,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = "Ep. ${ep.episodeNumber}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (!unlocked) VipGold else CrispWhite,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (resumeProgress != null && series.isPlayable && totalEpisodes > 0) {
                                    val pct = (completedCount.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = stringResource(R.string.para_ti_progress, resumeProgress.episodeNumber, completedCount, totalEpisodes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VipGold
                                        )
                                        LinearProgressIndicator(
                                            progress = { if (pct > 0f) pct else 0.08f },
                                            color = ChispaRed,
                                            trackColor = NoirBorder,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(50))
                                        )
                                    }
                                }
                            }

                            // DramaBox-style Right Vertical Social Action Rail
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .testTag("para_ti_social_rail_${series.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val displayLikes = if (series.likesCount > 0L) {
                                    series.likesCount
                                } else {
                                    series.popularityScore + (if (isLiked) 1L else 0L)
                                }
                                ParaTiRailActionButton(
                                    icon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    tint = if (isLiked) ChispaRed else CrispWhite,
                                    label = "$displayLikes",
                                    contentDescription = if (isLiked) stringResource(R.string.player_unlike_cd) else stringResource(R.string.player_like_cd),
                                    testTag = "para_ti_like_${series.id}",
                                    onClick = { onToggleLike(series.id) }
                                )
                                ParaTiRailActionButton(
                                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                    tint = CrispWhite,
                                    label = "$totalEpisodes ep.",
                                    contentDescription = stringResource(R.string.para_ti_view_all_episodes_cd),
                                    testTag = "para_ti_episodes_${series.id}",
                                    onClick = { onOpenSeries(series) }
                                )
                                ParaTiRailActionButton(
                                    icon = Icons.Filled.Share,
                                    tint = CrispWhite,
                                    label = stringResource(R.string.action_share),
                                    contentDescription = stringResource(R.string.player_share_series_cd),
                                    testTag = "para_ti_share_${series.id}",
                                    onClick = { onShareSeries(series) }
                                )
                            }
                        }

                        // Live Synchronized Character-Colored Subtitles
                        if (localShowSubtitles && series.isPlayable && isTargetUnlocked && activeCue != null) {
                            val speakerColor = speakerColorFor(activeCue.speakerColorKey)
                            Surface(
                                color = ObsidianBg.copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, speakerColor.copy(alpha = 0.45f)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("para_ti_subtitle_box_${series.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = activeCue.speaker.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = speakerColor,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = activeCue.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CrispWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Interactive Media3 Transport Scrubber & Controls
                        if (series.isPlayable && activeEpisode != null && isTargetUnlocked) {
                            Surface(
                                color = NoirSurfaceGlass,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NoirBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("para_ti_transport_${series.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { isFeedPlaying = !isFeedPlaying }
                                            .testTag("para_ti_play_pause_${series.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(ChispaRed),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isFeedPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isFeedPlaying) {
                                                    stringResource(R.string.para_ti_pause_preview_cd)
                                                } else {
                                                    stringResource(R.string.para_ti_play_preview_cd)
                                                },
                                                tint = CrispWhite,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Slider(
                                        value = currentSec.toFloat().coerceIn(0f, epDurationSec.toFloat()),
                                        onValueChange = { secFloat ->
                                            val targetSec = secFloat.toInt().coerceIn(0, epDurationSec)
                                            positionSecByEpisodeId[activeEpisode.id] = targetSec
                                            if (hasRealVideo) {
                                                pageExoPlayer?.seekTo(targetSec * 1000L)
                                            }
                                            onProgressUpdate(series, activeEpisode, targetSec)
                                        },
                                        valueRange = 0f..epDurationSec.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = ChispaRed,
                                            activeTrackColor = ChispaRed,
                                            inactiveTrackColor = NoirBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                            .testTag("para_ti_seek_${series.id}")
                                    )

                                    Text(
                                        text = "${formatDuration(currentSec)}/${formatDuration(epDurationSec)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMuted
                                    )

                                    Surface(
                                        color = NoirSurfaceElevated,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, if (localSpeed != 1.0f) VipGold else NoirBorder),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                                                val idx = speeds.indexOfFirst { abs(it - localSpeed) < 0.05f }
                                                localSpeed = speeds[(idx + 1) % speeds.size]
                                                onCyclePlaybackSpeed()
                                            }
                                            .testTag("para_ti_speed_${series.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Speed,
                                                contentDescription = stringResource(R.string.para_ti_speed_cd),
                                                tint = if (localSpeed != 1.0f) VipGold else CrispWhite,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = if (localSpeed % 1f == 0f) "${localSpeed.toInt()}x" else "${localSpeed}x",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (localSpeed != 1.0f) VipGold else CrispWhite,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                showQualityPanel = false
                                                showVolumePanel = !showVolumePanel
                                            }
                                            .testTag("para_ti_volume_btn_${series.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isFeedMuted || feedVolume <= 0.01f) {
                                                Icons.AutoMirrored.Filled.VolumeOff
                                            } else {
                                                Icons.AutoMirrored.Filled.VolumeUp
                                            },
                                            contentDescription = stringResource(R.string.para_ti_adjust_volume_cd),
                                            tint = if (showVolumePanel) VipGold else CrispWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Primary CTA Row (Full Player + My List)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val launchEpNumber = activeEpisode?.episodeNumber ?: initialEpisodeNumber
                            Button(
                                onClick = {
                                    if (series.isPlayable) {
                                        val startPos = activeEpisode?.let { positionSecByEpisodeId[it.id] }
                                        onStartOrContinue(series, launchEpNumber, startPos)
                                    } else {
                                        onOpenSeries(series)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (series.isPlayable) ChispaRed else NoirSurfaceElevated,
                                    contentColor = CrispWhite
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("para_ti_play_${series.id}")
                            ) {
                                Icon(
                                    imageVector = if (series.isPlayable) Icons.Filled.PlayArrow else Icons.Filled.Schedule,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        !series.isPlayable -> stringResource(R.string.para_ti_view_details)
                                        resumeProgress != null -> stringResource(R.string.para_ti_continue_ep, launchEpNumber)
                                        launchEpNumber > 1L -> stringResource(R.string.para_ti_watch_ep, launchEpNumber)
                                        else -> stringResource(R.string.para_ti_start_ep1)
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { onToggleMyList(series.id) },
                                border = BorderStroke(1.dp, if (inMyList) VipGold else NoirBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("para_ti_mylist_${series.id}")
                            ) {
                                Icon(
                                    imageVector = if (inMyList) Icons.Filled.BookmarkAdded else Icons.Filled.Add,
                                    contentDescription = if (inMyList) {
                                        stringResource(R.string.player_in_mylist_cd)
                                    } else {
                                        stringResource(R.string.player_add_mylist_cd)
                                    },
                                    tint = if (inMyList) VipGold else CrispWhite
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParaTiRailActionButton(
    icon: ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    testTag: String,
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
            maxLines = 1
        )
    }
}
