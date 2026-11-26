package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.model.CHISPA_CATALOG_GENRES
import com.example.model.ContinueWatchingEntry
import com.example.model.Episode
import com.example.model.MicroDrama
import com.example.model.MonetizationConfig
import com.example.model.SearchResults
import com.example.model.Series
import com.example.model.WatchProgress
import com.example.ui.components.ChispaStatusBadge
import com.example.ui.components.ParaTiExoFeed
import com.example.ui.components.SeriesPosterImage
import com.example.ui.components.TestAdBanner
import com.example.ui.components.formatDuration
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.NoirSurfaceGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark

@Composable
fun ParaTiScreen(
    seriesList: List<Series>,
    episodes: List<Episode>,
    myListIds: Set<String>,
    likedSeriesIds: Set<String> = emptySet(),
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
    onToggleLike: (String) -> Unit = {},
    onShareSeries: (Series) -> Unit = {},
    modifier: Modifier = Modifier
) {
    ParaTiExoFeed(
        seriesList = seriesList,
        episodes = episodes,
        myListIds = myListIds,
        likedSeriesIds = likedSeriesIds,
        progressByEpisode = progressByEpisode,
        isFeedActive = isFeedActive,
        isEpisodeUnlocked = isEpisodeUnlocked,
        videoQuality = videoQuality,
        showSubtitles = showSubtitles,
        playbackSpeed = playbackSpeed,
        onSelectVideoQuality = onSelectVideoQuality,
        onToggleSubtitles = onToggleSubtitles,
        onCyclePlaybackSpeed = onCyclePlaybackSpeed,
        onOpenSeries = onOpenSeries,
        onStartOrContinue = onStartOrContinue,
        onLockedEpisodeClick = onLockedEpisodeClick,
        onProgressUpdate = onProgressUpdate,
        onToggleMyList = onToggleMyList,
        onToggleLike = onToggleLike,
        onShareSeries = onShareSeries,
        modifier = modifier
    )
}

@Composable
fun PopularScreen(
    seriesList: List<Series>,
    config: MonetizationConfig,
    isUserPremium: Boolean,
    continueWatching: List<ContinueWatchingEntry> = emptyList(),
    recommendedSeries: List<Series> = emptyList(),
    recentSeries: List<Series> = emptyList(),
    microDramas: List<MicroDrama> = emptyList(),
    onOpenSeries: (Series) -> Unit,
    onContinueEpisode: (ContinueWatchingEntry) -> Unit = { onOpenSeries(it.series) },
    onToggleMicroDramaFavorite: (String) -> Unit = {},
    onToggleMicroDramaBookmark: (String) -> Unit = {},
    onOpenMicroDrama: (MicroDrama) -> Unit = {},
    onUpgradeClick: () -> Unit,
    onBannerDisplayed: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val categories = remember(seriesList) {
        (listOf("Todas") + CHISPA_CATALOG_GENRES + seriesList.map { it.category }).distinct()
    }
    var selectedCategory by remember { mutableStateOf("Todas") }
    val filtered = remember(seriesList, selectedCategory) {
        if (selectedCategory == "Todas") seriesList
        else seriesList.filter { s ->
            s.category.equals(selectedCategory, ignoreCase = true) ||
                s.category.contains(selectedCategory, ignoreCase = true) ||
                s.tags.any { tag -> tag.equals(selectedCategory, ignoreCase = true) }
        }
    }
    val filteredMicroDramas = remember(microDramas, selectedCategory) {
        if (selectedCategory == "Todas") microDramas
        else microDramas.filter { d ->
            d.effectiveCategory.equals(selectedCategory, ignoreCase = true) ||
                d.genre.equals(selectedCategory, ignoreCase = true) ||
                d.metadata.tags.any { tag -> tag.equals(selectedCategory, ignoreCase = true) }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("popular_catalog_grid")
        ) {
            if (continueWatching.isNotEmpty()) {
                item(span = { GridItemSpan(columns) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Continuar viendo",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(continueWatching, key = { it.progress.episodeId }) { entry ->
                                val pct = (entry.progress.progressSeconds.toFloat() / entry.episode.durationSeconds.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                                    border = BorderStroke(1.dp, NoirBorder),
                                    modifier = Modifier
                                        .width(200.dp)
                                        .clickable { onContinueEpisode(entry) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            SeriesPosterImage(
                                                series = entry.series,
                                                modifier = Modifier
                                                    .width(42.dp)
                                                    .aspectRatio(9f / 16f)
                                                    .clip(MaterialTheme.shapes.small)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(entry.series.title, style = MaterialTheme.typography.labelLarge, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("Ep. ${entry.episode.episodeNumber}", style = MaterialTheme.typography.labelSmall, color = VipGold)
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { pct },
                                            color = ChispaRed,
                                            trackColor = NoirBorder,
                                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(columns) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = ChispaRed)
                        Text(
                            text = "Catálogo y Tendencias",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrispWhite
                        )
                    }

                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .testTag("popular_genre_chips_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChispaRed,
                                    selectedLabelColor = CrispWhite
                                ),
                                modifier = Modifier.testTag("popular_cat_$cat")
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(columns) }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Próximamente llegarán estrenos en «$selectedCategory». Explora Todas o crea una serie original en AI Series Studio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { series ->
                    val rank = seriesList.indexOfFirst { it.id == series.id } + 1
                    PopularSeriesCard(
                        series = series,
                        rank = rank,
                        onClick = { onOpenSeries(series) }
                    )
                }
            }

            if (recommendedSeries.isNotEmpty() && selectedCategory == "Todas") {
                item(span = { GridItemSpan(columns) }) {
                    CatalogPosterRow(
                        title = "Recomendaciones personalizadas",
                        series = recommendedSeries,
                        tagPrefix = "popular_rec",
                        onOpenSeries = onOpenSeries
                    )
                }
            }

            val newReleasesRow = recentSeries.ifEmpty { seriesList.filter { !it.isPlayable } }
            if (newReleasesRow.isNotEmpty() && selectedCategory == "Todas") {
                item(span = { GridItemSpan(columns) }) {
                    CatalogPosterRow(
                        title = "Nuevos estrenos y próximos",
                        series = newReleasesRow,
                        tagPrefix = "popular_new",
                        onOpenSeries = onOpenSeries
                    )
                }
            }

            if (filteredMicroDramas.isNotEmpty()) {
                item(span = { GridItemSpan(columns) }) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("popular_microdramas_section")
                    ) {
                        Text(
                            text = "MicroDramas en directo (${filteredMicroDramas.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(filteredMicroDramas, key = { "md_${it.id}" }) { drama ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            drama.favorite -> ChispaRed.copy(alpha = 0.6f)
                                            drama.inMyList -> VipGold.copy(alpha = 0.6f)
                                            else -> NoirBorder
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(210.dp)
                                        .clickable { onOpenMicroDrama(drama) }
                                        .testTag("microdrama_card_${drama.id}")
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(124.dp)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(ChispaRed.copy(alpha = 0.25f), NoirSurfaceElevated)
                                                    )
                                                )
                                        ) {
                                            val thumb = drama.effectiveThumbnailUrl
                                            if (!thumb.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = thumb,
                                                    contentDescription = "Miniatura de ${drama.title}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Movie,
                                                    contentDescription = null,
                                                    tint = VipGold.copy(alpha = 0.65f),
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .align(Alignment.Center)
                                                )
                                            }
                                            ChispaStatusBadge(
                                                text = drama.effectiveCategory,
                                                containerColor = ObsidianBg.copy(alpha = 0.86f),
                                                contentColor = VipGold,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp)
                                            )
                                            IconButton(
                                                onClick = { onToggleMicroDramaFavorite(drama.id) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(48.dp)
                                                    .testTag("microdrama_fav_${drama.id}")
                                            ) {
                                                Icon(
                                                    imageVector = if (drama.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                    contentDescription = if (drama.favorite) "Quitar de favoritos" else "Marcar como favorito",
                                                    tint = if (drama.favorite) ChispaRed else CrispWhite
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = drama.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = CrispWhite,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = drama.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SilverMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${formatDuration(drama.effectiveDurationSeconds.toInt())} · ${drama.metadata.aspectRatio}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldSuccess
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Favorite,
                                                        contentDescription = null,
                                                        tint = ChispaRed,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = drama.likesCount.coerceAtLeast(0L).toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CrispWhite
                                                    )
                                                    IconButton(
                                                        onClick = { onToggleMicroDramaBookmark(drama.id) },
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .testTag("microdrama_bookmark_${drama.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (drama.inMyList) {
                                                                Icons.Filled.BookmarkAdded
                                                            } else {
                                                                Icons.Filled.BookmarkAdd
                                                            },
                                                            contentDescription = if (drama.inMyList) {
                                                                "Quitar de Mi lista"
                                                            } else {
                                                                "Guardar en Mi lista"
                                                            },
                                                            tint = if (drama.inMyList) VipGold else SilverMuted
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isUserPremium) {
                item(span = { GridItemSpan(columns) }) {
                    TestAdBanner(
                        config = config,
                        placementId = "chispa_banner_popular",
                        onBannerDisplayed = onBannerDisplayed,
                        onUpgradeClick = onUpgradeClick
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogPosterRow(
    title: String,
    series: List<Series>,
    tagPrefix: String,
    onOpenSeries: (Series) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = CrispWhite
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(series, key = { "${tagPrefix}_${it.id}" }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier
                        .width(126.dp)
                        .clickable { onOpenSeries(item) }
                        .testTag("${tagPrefix}_${item.id}")
                ) {
                    Column {
                        SeriesPosterImage(
                            series = item,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 16f)
                        )
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = CrispWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = VipGold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopularSeriesCard(
    series: Series,
    rank: Int,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurface),
        border = BorderStroke(1.dp, NoirBorder),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("popular_card_${series.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(9f / 16f)
                    .clip(MaterialTheme.shapes.small)
            ) {
                SeriesPosterImage(series = series, modifier = Modifier.fillMaxSize())
                Surface(
                    color = ChispaRed,
                    shape = RoundedCornerShape(bottomEnd = 10.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispWhite,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChispaStatusBadge(
                        text = series.category,
                        containerColor = NoirSurfaceElevated,
                        contentColor = SilverMuted
                    )
                    if (!series.isPlayable) {
                        ChispaStatusBadge(
                            text = "Próximamente",
                            containerColor = VipGoldDark,
                            contentColor = VipGold
                        )
                    }
                }
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = series.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (series.isPlayable) "${series.episodeCount} episodios" else "En producción",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (series.isPlayable) EmeraldSuccess else VipGold
                    )
                    Text(
                        text = "Popularidad: ${series.popularityScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
            }
        }
    }
}

@Composable
fun NovedadesScreen(
    recentReleases: List<Pair<Series, Episode>>,
    upcomingSeries: List<Series>,
    config: MonetizationConfig,
    isUserPremium: Boolean,
    isEpisodeUnlocked: (Episode) -> Boolean,
    onOpenEpisode: (Series, Episode) -> Unit,
    onOpenSeries: (Series) -> Unit,
    onUpgradeClick: () -> Unit,
    onBannerDisplayed: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("novedades_list")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.NewReleases, contentDescription = null, tint = ChispaRed)
                Text(
                    text = "Últimos estrenos",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrispWhite
                )
            }
        }

        items(recentReleases, key = { it.second.id }) { (series, ep) ->
            val unlocked = isEpisodeUnlocked(ep)
            val playable = series.isPlayable && ep.hasPlayableContent
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, NoirBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (playable) onOpenEpisode(series, ep) else onOpenSeries(series)
                    }
                    .testTag("novedad_ep_${ep.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SeriesPosterImage(
                        series = series,
                        modifier = Modifier
                            .width(64.dp)
                            .aspectRatio(9f / 16f)
                            .clip(MaterialTheme.shapes.small)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${series.title} · Ep. ${ep.episodeNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChispaRed,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ep.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispWhite
                        )
                        Text(
                            text = ep.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted,
                            maxLines = 2,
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
                                    !playable -> "Sin contenido"
                                    ep.premium && !unlocked -> "Premium"
                                    ep.hasRealVideo -> "Vídeo CDN"
                                    else -> "Escenas listas"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    !playable -> SilverMuted
                                    ep.premium && !unlocked -> VipGold
                                    else -> EmeraldSuccess
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (playable) onOpenEpisode(series, ep) else onOpenSeries(series)
                        },
                        enabled = playable
                    ) {
                        Icon(
                            imageVector = if (playable) Icons.Filled.PlayArrow else Icons.Filled.Schedule,
                            contentDescription = if (playable) "Reproducir episodio ${ep.episodeNumber}" else "Sin contenido disponible",
                            tint = if (playable) CrispWhite else SilverMuted
                        )
                    }
                }
            }
        }

        if (upcomingSeries.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Próximos estrenos en producción",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
            }
            items(upcomingSeries, key = { it.id }) { series ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSeries(series) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SeriesPosterImage(
                            series = series,
                            modifier = Modifier
                                .width(64.dp)
                                .aspectRatio(9f / 16f)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ChispaStatusBadge(
                                text = "Próximamente · Sin episodios",
                                containerColor = VipGoldDark,
                                contentColor = VipGold
                            )
                            Text(series.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(
                                series.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (!isUserPremium) {
            item {
                TestAdBanner(
                    config = config,
                    placementId = "chispa_banner_novedades",
                    onBannerDisplayed = onBannerDisplayed,
                    onUpgradeClick = onUpgradeClick
                )
            }
        }
    }
}

@Composable
fun SearchScreen(
    query: String,
    results: SearchResults,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onOpenSeries: (Series) -> Unit,
    onOpenEpisode: (Series, Episode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(16.dp)
            .testTag("search_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Buscar series, episodios o categorías...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = "Borrar búsqueda")
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChispaRed,
                    unfocusedBorderColor = NoirBorder,
                    focusedTextColor = CrispWhite,
                    unfocusedTextColor = CrispWhite
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input_field")
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("search_close_button")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Cerrar buscador", tint = CrispWhite)
            }
        }

        if (query.isBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = SlateDim, modifier = Modifier.size(48.dp))
                    Text("Explora el catálogo real de CHISPA", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Text("Prueba con «Cenizas», «Episodio 9», «Millonario» o «Suspense».", style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                }
            }
        } else if (results.series.isEmpty() && results.episodes.isEmpty() && results.categories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_empty_state"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Sin coincidencias para «$query»", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    Text("No mostramos resultados ficticios. Prueba con otro título o categoría.", style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                    OutlinedButton(onClick = onClear) {
                        Text("Limpiar búsqueda")
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (results.categories.isNotEmpty()) {
                    item {
                        Text("Categorías", style = MaterialTheme.typography.titleMedium, color = VipGold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            results.categories.forEach { cat ->
                                ChispaStatusBadge(cat, NoirSurfaceElevated, CrispWhite)
                            }
                        }
                    }
                }

                if (results.series.isNotEmpty()) {
                    item {
                        Text("Series (${results.series.size})", style = MaterialTheme.typography.titleMedium, color = VipGold)
                    }
                    items(results.series, key = { "s_${it.id}" }) { series ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = NoirSurface),
                            border = BorderStroke(1.dp, NoirBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSeries(series) }
                                .testTag("search_result_series_${series.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SeriesPosterImage(
                                    series = series,
                                    modifier = Modifier
                                        .width(54.dp)
                                        .aspectRatio(9f / 16f)
                                        .clip(MaterialTheme.shapes.small)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(series.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                    Text(
                                        "${series.category} · ${if (series.isPlayable) "${series.episodeCount} episodios" else "Próximamente"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SilverMuted
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.episodes.isNotEmpty()) {
                    item {
                        Text("Episodios (${results.episodes.size})", style = MaterialTheme.typography.titleMedium, color = VipGold)
                    }
                    items(results.episodes, key = { "e_${it.second.id}" }) { (series, ep) ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = NoirSurface),
                            border = BorderStroke(1.dp, NoirBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenEpisode(series, ep) }
                                .testTag("search_result_episode_${ep.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${series.title} · Ep. ${ep.episodeNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChispaRed
                                    )
                                    Text(ep.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                    Text(ep.description, style = MaterialTheme.typography.bodyMedium, color = SilverMuted, maxLines = 2)
                                }
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Reproducir", tint = CrispWhite)
                            }
                        }
                    }
                }
            }
        }
    }
}
