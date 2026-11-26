package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch
import com.example.model.Episode
import com.example.model.MonetizationConfig
import com.example.model.Series
import com.example.model.WatchProgress
import com.example.ui.components.ChispaStatusBadge
import com.example.ui.components.SeriesPosterImage
import com.example.ui.components.TestAdBanner
import com.example.ui.components.formatDuration
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.NoirSurfaceGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark

@Composable
fun SeriesDetailScreen(
    series: Series?,
    episodes: List<Episode>,
    inMyList: Boolean,
    isLiked: Boolean = false,
    progressByEpisode: Map<String, WatchProgress>,
    config: MonetizationConfig,
    isUserPremium: Boolean,
    isEpisodeUnlocked: (Episode) -> Boolean,
    similarSeries: List<Series> = emptyList(),
    onOpenSeries: (Series) -> Unit = {},
    onBack: () -> Unit,
    onPlayEpisode: (Series, Episode) -> Unit,
    onLockedEpisodeClick: (Episode) -> Unit,
    onUnavailableEpisodeClick: (Episode) -> Unit,
    onToggleMyList: (String) -> Unit,
    onToggleLike: (String) -> Unit = {},
    onShareSeries: (Series) -> Unit = {},
    onReportSeries: (Series) -> Unit = {},
    onUpgradeClick: () -> Unit,
    onBannerDisplayed: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    if (series == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Serie no encontrada", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                OutlinedButton(onClick = onBack) { Text("Volver") }
            }
        }
        return
    }

    val sortedEpisodes = episodes.filter { it.seriesId == series.id }.sortedBy { it.episodeNumber }
    val totalDurationSeconds = sortedEpisodes.sumOf { it.durationSeconds.toInt() }
    val resumeProgress = progressByEpisode.values
        .filter { it.seriesId == series.id }
        .maxByOrNull { it.episodeNumber }

    val primaryEpisode = when {
        !series.isPlayable || sortedEpisodes.isEmpty() -> null
        resumeProgress != null && !resumeProgress.completed ->
            sortedEpisodes.firstOrNull { it.episodeNumber == resumeProgress.episodeNumber } ?: sortedEpisodes.first()
        resumeProgress != null && resumeProgress.completed ->
            sortedEpisodes.firstOrNull { it.episodeNumber == resumeProgress.episodeNumber + 1L } ?: sortedEpisodes.first()
        else -> sortedEpisodes.first()
    }

    val heroPosterScale = remember(series.id) { Animatable(1.06f) }
    val heroTextAlpha = remember(series.id) { Animatable(0f) }
    val heroTextTranslationY = remember(series.id) { Animatable(24f) }

    LaunchedEffect(series.id) {
        launch {
            heroPosterScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
        launch {
            heroTextAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
        launch {
            heroTextTranslationY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("series_detail_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 36.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("series_detail_lazy_column")
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clipToBounds()
                ) {
                    SeriesPosterImage(
                        series = series,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = heroPosterScale.value
                                scaleY = heroPosterScale.value
                            }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ObsidianBg.copy(alpha = 0.55f),
                                        Color.Transparent,
                                        ObsidianBg.copy(alpha = 0.88f),
                                        ObsidianBg
                                    )
                                )
                            )
                    )

                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(NoirSurfaceGlass)
                            .testTag("series_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = CrispWhite
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { onReportSeries(series) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NoirSurfaceGlass)
                                .testTag("series_detail_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = stringResource(R.string.series_detail_report_cd),
                                tint = CrispWhite
                            )
                        }

                        IconButton(
                            onClick = { onShareSeries(series) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NoirSurfaceGlass)
                                .testTag("series_detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.series_detail_share_cd),
                                tint = CrispWhite
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .graphicsLayer {
                                alpha = heroTextAlpha.value
                                translationY = heroTextTranslationY.value
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChispaStatusBadge(
                                text = series.category,
                                containerColor = ChispaRed,
                                contentColor = CrispWhite
                            )
                            ChispaStatusBadge(
                                text = if (series.isPlayable) "Disponible" else "Próximamente · Sin episodios",
                                containerColor = if (series.isPlayable) EmeraldSuccess.copy(alpha = 0.2f) else VipGoldDark,
                                contentColor = if (series.isPlayable) EmeraldSuccess else VipGold
                            )
                        }
                        Text(
                            text = series.title,
                            style = MaterialTheme.typography.displaySmall,
                            color = CrispWhite
                        )
                        Text(
                            text = if (series.isPlayable) {
                                "${sortedEpisodes.size} episodios · Duración total ${formatDuration(totalDurationSeconds)}"
                            } else {
                                "Contenido en preparación · Aún no publicado"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = SilverMuted
                        )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = series.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SilverMuted
                    )

                    if (series.castSummary.isNotBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = NoirSurface),
                            border = BorderStroke(1.dp, NoirBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("series_detail_cast_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = VipGold)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Reparto y Personajes",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VipGold
                                    )
                                    Text(
                                        text = series.castSummary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CrispWhite
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (primaryEpisode != null) {
                                    if (isEpisodeUnlocked(primaryEpisode)) {
                                        onPlayEpisode(series, primaryEpisode)
                                    } else {
                                        onLockedEpisodeClick(primaryEpisode)
                                    }
                                }
                            },
                            enabled = series.isPlayable && primaryEpisode != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChispaRed,
                                disabledContainerColor = NoirSurfaceElevated,
                                disabledContentColor = SilverMuted
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("series_detail_play_button")
                        ) {
                            Icon(
                                imageVector = if (series.isPlayable) Icons.Filled.PlayArrow else Icons.Filled.Schedule,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !series.isPlayable || primaryEpisode == null -> "Aún no disponible"
                                    resumeProgress != null -> "Continuar Ep. ${primaryEpisode.episodeNumber}"
                                    else -> "Reproducir Ep. 1"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = { onToggleMyList(series.id) },
                            border = BorderStroke(1.dp, if (inMyList) VipGold else NoirBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("series_detail_mylist_button")
                        ) {
                            Icon(
                                imageVector = if (inMyList) Icons.Filled.BookmarkAdded else Icons.Filled.Add,
                                contentDescription = null,
                                tint = if (inMyList) VipGold else CrispWhite
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (inMyList) "En Mi lista" else "Mi lista", color = CrispWhite)
                        }

                        OutlinedButton(
                            onClick = { onToggleLike(series.id) },
                            border = BorderStroke(1.dp, if (isLiked) ChispaRed else NoirBorder),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("series_detail_like_button")
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isLiked) "Quitar me gusta" else "Me gusta",
                                tint = if (isLiked) ChispaRed else CrispWhite
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = series.likesCount.coerceAtLeast(0L).toString(),
                                color = CrispWhite,
                                modifier = Modifier.testTag("series_detail_likes_count_text")
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Episodios",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispWhite
                    )
                    if (series.isPlayable) {
                        val freeEps = sortedEpisodes.count { !it.premium }.takeIf { sortedEpisodes.isNotEmpty() }
                            ?: series.freeEpisodesCount.toInt()
                        val premEps = (sortedEpisodes.size - freeEps).coerceAtLeast(0)
                        Text(
                            text = "$freeEps gratuitos · $premEps Premium",
                            style = MaterialTheme.typography.labelSmall,
                            color = VipGold,
                            modifier = Modifier.testTag("series_detail_free_premium_summary")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (!series.isPlayable || sortedEpisodes.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurface),
                        border = BorderStroke(1.dp, VipGold.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("series_unavailable_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.VideocamOff, contentDescription = null, tint = VipGold)
                                Text(
                                    text = "Serie en producción — Sin episodios publicados",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VipGold
                                )
                            }
                            Text(
                                text = "CHISPA no permite reproducir contenido inexistente ni simula episodios falsos. Añade esta serie a Mi lista para recibir novedades cuando se publiquen sus episodios.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverMuted
                            )
                        }
                    }
                }
            } else {
                items(sortedEpisodes, key = { it.id }) { ep ->
                    val releaseOpen = com.example.model.ChispaCdnValidator.isReleaseWindowOpen(ep.scheduledAt)
                    val unlocked = isEpisodeUnlocked(ep)
                    val playable = ep.hasPlayableContent && releaseOpen
                    val progress = progressByEpisode[ep.id]
                    val pct = if (progress != null && ep.durationSeconds > 0) {
                        (progress.progressSeconds.toFloat() / ep.durationSeconds.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    val borderColor = when {
                        !releaseOpen -> VipGold.copy(alpha = 0.45f)
                        !playable -> AmberWarning.copy(alpha = 0.45f)
                        !unlocked -> VipGold.copy(alpha = 0.55f)
                        else -> NoirBorder
                    }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (playable) NoirSurface else NoirSurfaceElevated.copy(alpha = 0.7f)
                        ),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 5.dp)
                            .clickable {
                                when {
                                    !playable -> onUnavailableEpisodeClick(ep)
                                    !unlocked -> onLockedEpisodeClick(ep)
                                    else -> onPlayEpisode(series, ep)
                                }
                            }
                            .testTag("episode_row_${ep.episodeNumber}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = when {
                                            !playable -> NoirBorder
                                            !unlocked -> VipGoldDark
                                            else -> ChispaRed.copy(alpha = 0.16f)
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "EP ${ep.episodeNumber}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = when {
                                                !playable -> SilverMuted
                                                !unlocked -> VipGold
                                                else -> ChispaRed
                                            },
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ep.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (playable) CrispWhite else SilverMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = formatDuration(ep.durationSeconds.toInt()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SilverMuted
                                            )
                                            Text(
                                                text = when {
                                                    !releaseOpen -> "Estreno: ${ep.scheduledAt}"
                                                    !playable -> "Sin contenido disponible"
                                                    !unlocked -> "Bloqueado · Suscripción / Premium"
                                                    ep.hasRealVideo -> "Publicado · Vídeo CDN"
                                                    else -> "Escenas listas · Vídeo CDN pendiente"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    !releaseOpen -> VipGold
                                                    !playable -> SilverMuted
                                                    !unlocked -> VipGold
                                                    ep.hasRealVideo -> EmeraldSuccess
                                                    else -> AmberWarning
                                                }
                                            )
                                        }
                                    }
                                }

                                when {
                                    !releaseOpen -> Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = "Estreno programado",
                                        tint = VipGold
                                    )
                                    !playable -> Icon(
                                        imageVector = Icons.Filled.VideocamOff,
                                        contentDescription = "Sin contenido disponible",
                                        tint = SilverMuted
                                    )
                                    progress?.completed == true -> Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Completado",
                                        tint = EmeraldSuccess
                                    )
                                    !unlocked -> Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Episodio Premium bloqueado",
                                        tint = VipGold
                                    )
                                    else -> Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Reproducir episodio ${ep.episodeNumber}",
                                        tint = CrispWhite
                                    )
                                }
                            }

                            Text(
                                text = ep.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (pct > 0f && progress?.completed != true) {
                                LinearProgressIndicator(
                                    progress = { pct },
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
                }
            }

            if (similarSeries.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(18.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("series_detail_similar_section"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Recomendaciones similares",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(similarSeries, key = { it.id }) { sim ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                    border = BorderStroke(1.dp, NoirBorder),
                                    modifier = Modifier
                                        .width(126.dp)
                                        .clickable { onOpenSeries(sim) }
                                        .testTag("similar_series_${sim.id}")
                                ) {
                                    Column {
                                        SeriesPosterImage(
                                            series = sim,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(9f / 16f)
                                        )
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = sim.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = CrispWhite,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = sim.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VipGold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isUserPremium) {
                item {
                    Spacer(Modifier.height(16.dp))
                    TestAdBanner(
                        config = config,
                        placementId = "chispa_banner_series_detail",
                        onBannerDisplayed = onBannerDisplayed,
                        onUpgradeClick = onUpgradeClick,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}
