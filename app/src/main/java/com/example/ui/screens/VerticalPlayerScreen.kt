package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Episode
import com.example.model.Series
import com.example.model.WatchProgress
import com.example.ui.components.ChispaStatusBadge
import com.example.ui.components.VerticalVideoItem
import com.example.ui.components.VerticalVideoPlayer
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark
import com.example.viewmodel.PlayerPlaybackUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerticalPlayerScreen(
    playerState: PlayerPlaybackUiState,
    progressByEpisode: Map<String, WatchProgress>,
    isEpisodeUnlocked: (Episode) -> Boolean,
    coinBalance: Long = 0L,
    effectiveCoinCost: (Episode) -> Long = { it.coinCost },
    rewardedAdsRemainingToday: Int = 5,
    isInMyList: Boolean = false,
    isSeriesLiked: Boolean = false,
    showSeriesInfoAction: Boolean = !playerState.isPreviewMode && playerState.standaloneMicroDramaId == null,
    onTogglePlayPause: () -> Unit,
    onSetPlaying: (Boolean) -> Unit,
    onSeekTo: (Int) -> Unit,
    onTick: (Int) -> Unit,
    onCyclePlaybackSpeed: () -> Unit = {},
    onSelectVideoQuality: (String) -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    onVolumeChange: (Float) -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onToggleMyList: (String) -> Unit = {},
    onToggleLike: (String) -> Unit = {},
    onShareSeries: (Series) -> Unit = {},
    onOpenSeriesInfo: (Series) -> Unit = {},
    onSelectEpisode: (Long) -> Unit,
    onLockedEpisodeClick: (Episode) -> Unit,
    onUnlockWithCoins: (Episode) -> Unit = {},
    onUnlockWithRewardedAd: (Episode) -> Unit = {},
    onFinishEpisodeNow: () -> Unit,
    onContinueNow: () -> Unit,
    onCancelAutoplay: () -> Unit,
    onSetPlayerError: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val series = playerState.series
    val episode = playerState.episode
    if (series == null || episode == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .testTag("vertical_player_screen"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("No hay ningún episodio cargado.", color = CrispWhite)
                OutlinedButton(onClick = onBack) { Text("Volver al catálogo") }
            }
        }
        return
    }

    var showEpisodeDrawer by remember { mutableStateOf(false) }

    val sortedEpisodes = remember(playerState.allSeriesEpisodes) {
        playerState.allSeriesEpisodes.sortedBy { it.episodeNumber }
    }
    val videoItems = sortedEpisodes.map { ep ->
        VerticalVideoItem(
            series = series,
            episode = ep,
            isUnlocked = isEpisodeUnlocked(ep),
            coinCost = effectiveCoinCost(ep)
        )
    }
    val activeIndex = videoItems.indexOfFirst { it.episode.id == episode.id }.coerceAtLeast(0)
    val nextEp = playerState.nextEpisode

    VerticalVideoPlayer(
        items = videoItems,
        activeIndex = activeIndex,
        isPlaying = playerState.isPlaying,
        currentPositionSeconds = playerState.currentPositionSeconds,
        durationSeconds = playerState.durationSeconds,
        playbackSpeed = playerState.playbackSpeed,
        volume = playerState.volume,
        isMuted = playerState.isMuted,
        isFullscreen = playerState.isFullscreen,
        showSubtitles = playerState.showSubtitles,
        showEndCard = playerState.showEndCard,
        playerError = playerState.playerError,
        coinBalance = coinBalance,
        rewardedAdsRemainingToday = rewardedAdsRemainingToday,
        videoQuality = playerState.videoQuality,
        preferredLanguage = playerState.preferredLanguage,
        isPreviewMode = playerState.isPreviewMode,
        showSeriesInfoAction = showSeriesInfoAction,
        isInMyList = { isInMyList },
        isSeriesLiked = { isSeriesLiked },
        onSelectPage = { _, item ->
            if (item.isUnlocked && item.episode.id != episode.id) {
                onSelectEpisode(item.episode.episodeNumber)
            }
        },
        onTogglePlayPause = onTogglePlayPause,
        onSetPlaying = onSetPlaying,
        onSeekTo = onSeekTo,
        onTick = onTick,
        onCyclePlaybackSpeed = onCyclePlaybackSpeed,
        onSelectVideoQuality = onSelectVideoQuality,
        onSelectLanguage = onSelectLanguage,
        onVolumeChange = onVolumeChange,
        onToggleMute = onToggleMute,
        onToggleFullscreen = onToggleFullscreen,
        onToggleSubtitles = onToggleSubtitles,
        onToggleMyList = onToggleMyList,
        onToggleLike = onToggleLike,
        onShareSeries = onShareSeries,
        onOpenSeriesInfo = onOpenSeriesInfo,
        onOpenEpisodesDrawer = { showEpisodeDrawer = true },
        onLockedEpisodeClick = onLockedEpisodeClick,
        onUnlockWithCoins = onUnlockWithCoins,
        onUnlockWithRewardedAd = onUnlockWithRewardedAd,
        onFinishEpisodeNow = onFinishEpisodeNow,
        onSetPlayerError = onSetPlayerError,
        onBack = onBack,
        modifier = modifier,
        endCardOverlay = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, if (playerState.isSeriesFinale) VipGold else ChispaRed),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .testTag("end_of_episode_card")
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (playerState.isSeriesFinale) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = VipGold,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Final de la serie",
                                style = MaterialTheme.typography.headlineMedium,
                                color = VipGold,
                                modifier = Modifier.testTag("series_finale_title")
                            )
                            Text(
                                text = "Has completado los ${sortedEpisodes.size} episodios de «${series.title}».",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SilverMuted,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onBack,
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Volver a la ficha", fontWeight = FontWeight.Bold)
                            }
                        } else if (nextEp != null) {
                            Text(
                                text = "Episodio ${episode.episodeNumber} completado",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldSuccess
                            )
                            Text(
                                text = "Siguiente: Ep. ${nextEp.episodeNumber} · ${nextEp.title}",
                                style = MaterialTheme.typography.titleLarge,
                                color = CrispWhite,
                                textAlign = TextAlign.Center
                            )
                            val isNextUnlocked = isEpisodeUnlocked(nextEp)
                            if (!isNextUnlocked) {
                                Text(
                                    text = "Episodio Premium · Desbloquéalo para continuar",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VipGold,
                                    textAlign = TextAlign.Center
                                )
                            } else if (!playerState.autoplayCancelled) {
                                Text(
                                    text = "Reproducción automática en ${playerState.countdownSeconds} s",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VipGold,
                                    modifier = Modifier.testTag("autoplay_countdown_text")
                                )
                            } else {
                                Text(
                                    text = "Autoplay cancelado",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SilverMuted,
                                    modifier = Modifier.testTag("autoplay_cancelled_text")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCancelAutoplay,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("cancel_autoplay_button")
                                ) {
                                    Text(if (playerState.autoplayCancelled) "Volver" else "Cancelar")
                                }
                                Button(
                                    onClick = {
                                        if (isNextUnlocked) {
                                            onContinueNow()
                                        } else {
                                            onCancelAutoplay()
                                            onLockedEpisodeClick(nextEp)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isNextUnlocked) ChispaRed else VipGold,
                                        contentColor = if (isNextUnlocked) CrispWhite else NoirSurface
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("continue_autoplay_now_button")
                                ) {
                                    Text(
                                        if (isNextUnlocked) "Continuar ahora" else "Desbloquear Ep. ${nextEp.episodeNumber}",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )

    // DramaBox Numbered Episodes Grid Drawer ModalBottomSheet
    if (showEpisodeDrawer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val chunkSize = 30
        val chunkCount = ((sortedEpisodes.size - 1).coerceAtLeast(0) / chunkSize) + 1
        var selectedRangeIdx by remember(episode.episodeNumber, sortedEpisodes.size) {
            mutableIntStateOf(
                ((episode.episodeNumber.toInt() - 1).coerceAtLeast(0) / chunkSize)
                    .coerceIn(0, (chunkCount - 1).coerceAtLeast(0))
            )
        }
        val visibleEps = remember(sortedEpisodes, selectedRangeIdx) {
            val startNum = selectedRangeIdx * chunkSize + 1L
            val endNum = (selectedRangeIdx + 1) * chunkSize.toLong()
            sortedEpisodes.filter { it.episodeNumber in startNum..endNum }.ifEmpty { sortedEpisodes }
        }

        ModalBottomSheet(
            onDismissRequest = { showEpisodeDrawer = false },
            sheetState = sheetState,
            containerColor = NoirSurface,
            modifier = Modifier.testTag("player_episodes_drawer_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${series.title} (${sortedEpisodes.size} eps)",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    ChispaStatusBadge("$coinBalance Chispas", VipGoldDark, VipGold)
                }

                if (chunkCount > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (idx in 0 until chunkCount) {
                            val from = idx * chunkSize + 1
                            val to = minOf((idx + 1) * chunkSize, sortedEpisodes.size)
                            val active = idx == selectedRangeIdx
                            Surface(
                                color = if (active) ChispaRed else NoirSurfaceElevated,
                                border = BorderStroke(1.dp, if (active) ChispaRed else NoirBorder),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { selectedRangeIdx = idx }
                            ) {
                                Text(
                                    text = "$from–$to",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrispWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 68.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    gridItems(visibleEps, key = { it.id }) { ep ->
                        val unlocked = isEpisodeUnlocked(ep)
                        val playable = ep.hasPlayableContent
                        val isCurrent = ep.id == episode.id
                        val prog = progressByEpisode[ep.id]
                        val completed = prog?.completed == true

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = when {
                                    isCurrent -> ChispaRed.copy(alpha = 0.24f)
                                    completed -> EmeraldSuccess.copy(alpha = 0.12f)
                                    else -> NoirSurfaceElevated
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isCurrent -> ChispaRed
                                    !unlocked -> VipGold.copy(alpha = 0.45f)
                                    else -> NoirBorder
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(64.dp)
                                .clickable(enabled = playable) {
                                    if (unlocked) {
                                        showEpisodeDrawer = false
                                        onSelectEpisode(ep.episodeNumber)
                                    } else {
                                        showEpisodeDrawer = false
                                        onLockedEpisodeClick(ep)
                                    }
                                }
                                .testTag("drawer_episode_${ep.episodeNumber}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = "${ep.episodeNumber}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (playable) CrispWhite else SilverMuted,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                when {
                                    isCurrent -> {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Reproduciendo",
                                            tint = ChispaRed,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .align(Alignment.TopEnd)
                                        )
                                    }
                                    !unlocked -> {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "Premium",
                                            tint = VipGold,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .align(Alignment.TopEnd)
                                        )
                                    }
                                    completed -> {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "Completado",
                                            tint = EmeraldSuccess,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .align(Alignment.TopEnd)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
