package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdPlacement
import com.example.data.AdTestMetrics
import com.example.model.ChispaCdnValidator
import com.example.model.ContentReport
import com.example.model.Episode
import com.example.model.ExternalMediaProviderConfig
import com.example.model.MicroDrama
import com.example.model.MicroDramaMetadata
import com.example.model.MonetizationConfig
import com.example.model.PaymentRecord
import com.example.model.ScriptVersionRecord
import com.example.model.Series
import com.example.model.SeriesBible
import com.example.model.StudioBrief
import com.example.model.StudioEpisodeDraft
import com.example.model.StudioProject
import com.example.model.UserProfile
import com.example.ui.components.ChispaStatusBadge
import com.example.ui.components.formatPriceEur
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark
import com.example.viewmodel.ChispaUiState

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    uiState: ChispaUiState,
    onRefresh: () -> Unit,
    onSaveSeries: (Series, Boolean) -> Unit,
    onSaveEpisode: (Episode, Boolean) -> Unit,
    onSaveMonetization: (MonetizationConfig) -> Unit,
    onVerifyPayment: (String, PaymentRecord, String) -> Unit = { _, _, _ -> },
    onToggleUserBlocked: (UserProfile, Boolean) -> Unit = { _, _ -> },
    onObserveStudioEpisodes: (String) -> Unit = {},
    onClearAiStatus: () -> Unit = {},
    onCreateStudioSeriesWithAi: (StudioBrief, (StudioProject) -> Unit) -> Unit = { _, _ -> },
    onSaveStudioBible: (StudioProject, SeriesBible) -> Unit = { _, _ -> },
    onSaveExternalProviders: (StudioProject, ExternalMediaProviderConfig) -> Unit = { _, _ -> },
    onGenerateNextStudioEpisode: (StudioProject, Int, String, Boolean) -> Unit = { _, _, _, _ -> },
    onSaveStudioEpisodeDraft: (StudioEpisodeDraft, String?, String?, Boolean) -> Unit = { _, _, _, _ -> },
    onApproveOrRejectStudioScript: (StudioEpisodeDraft, Boolean) -> Unit = { _, _ -> },
    onRegenerateScene: (StudioProject, StudioEpisodeDraft, Int, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onRewriteEpisode: (StudioProject, StudioEpisodeDraft, String, Boolean) -> Unit = { _, _, _, _ -> },
    onLoadScriptVersions: (String, String) -> Unit = { _, _ -> },
    onRestoreScriptVersion: (String, StudioEpisodeDraft, ScriptVersionRecord) -> Unit = { _, _, _ -> },
    onExportScript: (StudioProject, StudioEpisodeDraft) -> Unit = { _, _ -> },
    onExportProductionPack: (StudioProject, StudioEpisodeDraft) -> Unit = { _, _ -> },
    onDispatchSceneMedia: (StudioProject, StudioEpisodeDraft, com.example.model.StudioScene, String) -> Unit = { _, _, _, _ -> },
    onSaveStudioProjectDetails: (StudioProject) -> Unit = {},
    onPreviewStudioEpisode: (StudioProject, StudioEpisodeDraft) -> Unit = { _, _ -> },
    onPublishStudioEpisode: (StudioProject, StudioEpisodeDraft, Boolean) -> Unit = { _, _, _ -> },
    onSaveMicroDrama: (MicroDrama, Boolean) -> Unit = { _, _ -> },
    onDeleteMicroDrama: (String) -> Unit = {},
    onResolveReport: (ContentReport, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    if (!uiState.isAdmin) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("admin_access_denied"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = CrimsonError)
                Text("Acceso restringido", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
                Text("Solo cuentas con rol de administrador verificado pueden acceder al panel de CHISPA.", color = SilverMuted)
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)) {
                    Text("Volver")
                }
            }
        }
        return
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val moderationLabel = stringResource(R.string.moderation_tab_title)
    val tabs = listOf("AI Studio", "Analítica", "Series", "Episodios", "Monetización", "Usuarios", moderationLabel)

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = { Text("CHISPA Admin & Studio", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar datos")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NoirSurface,
                    titleContentColor = CrispWhite,
                    navigationIconContentColor = CrispWhite,
                    actionIconContentColor = CrispWhite
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("admin_dashboard")
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = NoirSurface,
                contentColor = ChispaRed,
                edgePadding = 8.dp
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) },
                        modifier = if (idx == 6) {
                            Modifier.testTag("admin_moderation_tab")
                        } else {
                            Modifier.testTag("admin_tab_$idx")
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> AiSeriesStudioTab(
                    uiState = uiState,
                    onObserveEpisodes = onObserveStudioEpisodes,
                    onClearAiStatus = onClearAiStatus,
                    onCreateSeriesWithAi = onCreateStudioSeriesWithAi,
                    onSaveBible = onSaveStudioBible,
                    onSaveProviders = onSaveExternalProviders,
                    onGenerateNextEpisode = onGenerateNextStudioEpisode,
                    onSaveEpisodeDraft = onSaveStudioEpisodeDraft,
                    onApproveOrRejectScript = onApproveOrRejectStudioScript,
                    onRegenerateScene = onRegenerateScene,
                    onRewriteEpisode = onRewriteEpisode,
                    onLoadScriptVersions = onLoadScriptVersions,
                    onRestoreScriptVersion = onRestoreScriptVersion,
                    onExportScript = onExportScript,
                    onExportProductionPack = onExportProductionPack,
                    onDispatchSceneMedia = onDispatchSceneMedia,
                    onSaveProjectDetails = onSaveStudioProjectDetails,
                    onPreviewEpisode = onPreviewStudioEpisode,
                    onPublishEpisode = onPublishStudioEpisode
                )
                1 -> AdminAnalyticsTab(uiState, onVerifyPayment)
                2 -> AdminSeriesTab(
                    seriesList = uiState.series,
                    microDramas = uiState.microDramas,
                    onSaveSeries = onSaveSeries,
                    onSaveMicroDrama = onSaveMicroDrama,
                    onDeleteMicroDrama = onDeleteMicroDrama
                )
                3 -> AdminEpisodesTab(uiState.series, uiState.episodes, onSaveEpisode)
                4 -> AdminMonetizationTab(
                    config = uiState.monetizationConfig,
                    adMetrics = uiState.adTestMetrics,
                    onSaveMonetization = onSaveMonetization
                )
                5 -> AdminUsersTab(uiState, onToggleUserBlocked)
                6 -> AdminModerationTab(
                    reports = uiState.adminReports,
                    onResolveReport = onResolveReport
                )
            }
        }
    }
}

@Composable
private fun AdminAnalyticsTab(
    uiState: ChispaUiState,
    onVerifyPayment: (String, PaymentRecord, String) -> Unit
) {
    val summary = uiState.adminAnalytics
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Analytics, contentDescription = null, tint = VipGold)
                Text("Métricas reales de Firestore", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }
            Text(
                "Datos obtenidos en tiempo real de analytics_events, payments y users. Nunca se muestran estadísticas inventadas.",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverMuted
            )
        }

        if (uiState.isAdminLoading) {
            item { CircularProgressIndicator(color = ChispaRed) }
        } else if (summary == null || (summary.totalPlaybacks == 0 && summary.registeredUsers == 0 && uiState.adminPayments.isEmpty())) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sin eventos registrados todavía. Cuando los usuarios con analítica aceptada reproduzcan episodios o realicen pagos, verás aquí las métricas reales.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val metrics = listOf(
                "Usuarios registrados" to summary.registeredUsers.toString(),
                "Usuarios activos" to summary.activeUsers.toString(),
                "Suscriptores VIP activos" to summary.subscribersCount.toString(),
                "Cuentas bloqueadas" to summary.blockedUsersCount.toString(),
                "Reproducciones iniciadas" to summary.totalPlaybacks.toString(),
                "Episodios completados" to summary.completedEpisodes.toString(),
                "Tiempo total visualizado" to "${summary.totalWatchSeconds} s",
                "Tiempo medio visualizado" to "${summary.averageWatchSeconds} s",
                "Abandonos registrados" to summary.abandonCount.toString(),
                "Compras de monedas" to summary.coinPurchasesCount.toString(),
                "Conversiones Premium" to "${summary.premiumConversions} (${"%.1f".format(java.util.Locale.US, summary.conversionRatePct)}%)",
                "Ingresos verificados" to formatPriceEur(summary.verifiedRevenueCents)
            )
            items(metrics) { (label, value) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, color = SilverMuted)
                        Text(value, color = CrispWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (summary.retentionByEpisode.isNotEmpty()) {
                item {
                    val entries = summary.retentionByEpisode.entries.sortedBy { it.key }.take(12)
                    val maxViews = entries.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Retención real por nº de episodio", style = MaterialTheme.typography.titleMedium, color = VipGold)
                            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                                val count = entries.size.coerceAtLeast(1)
                                val gap = 10.dp.toPx()
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)
                                entries.forEachIndexed { idx, entry ->
                                    val ratio = entry.value.toFloat() / maxViews.toFloat()
                                    val barH = (size.height * ratio).coerceAtLeast(6f)
                                    val x = idx * (barW + gap)
                                    drawRect(
                                        color = ChispaRed,
                                        topLeft = Offset(x, size.height - barH),
                                        size = Size(barW, barH)
                                    )
                                }
                            }
                            Text(
                                text = entries.joinToString(" · ") { "Ep.${it.key}: ${it.value}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }
                    }
                }
            }

            if (summary.popularSeriesIds.isNotEmpty() || summary.revenueBySeries.isNotEmpty()) {
                val seriesNames = uiState.series.associate { it.id to it.title }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurface),
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Series más vistas e ingresos", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            summary.popularSeriesIds.take(5).forEach { (sid, views) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(seriesNames[sid] ?: sid, color = SilverMuted, modifier = Modifier.weight(1f))
                                    Text("$views repr.", color = EmeraldSuccess, fontWeight = FontWeight.Bold)
                                }
                            }
                            summary.revenueBySeries.take(5).forEach { (itemId, cents) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(seriesNames[itemId] ?: itemId, color = SilverMuted, modifier = Modifier.weight(1f))
                                    Text(formatPriceEur(cents), color = VipGold, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.adminActivityLogs.isNotEmpty()) {
            item {
                Text("Registro de actividad administrativa (${uiState.adminActivityLogs.size})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
            }
            items(uiState.adminActivityLogs.take(15), key = { it.id }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${log.action.uppercase()} · ${log.targetType}", style = MaterialTheme.typography.labelSmall, color = VipGold)
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                    }
                }
            }
        }

        if (uiState.adminPayments.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pagos e intenciones recientes (${uiState.adminPayments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
            }
            items(uiState.adminPayments, key = { "${it.userId}_${it.id}" }) { payment ->
                val badgeColor = when (payment.status) {
                    "verified" -> EmeraldSuccess
                    "pending_verification" -> AmberWarning
                    else -> CrimsonError
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${payment.itemType.uppercase()} · ${payment.itemId}",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatPriceEur(payment.amountCents),
                                style = MaterialTheme.typography.titleMedium,
                                color = VipGold
                            )
                        }
                        val providerLabel = when {
                            payment.providerReference.startsWith("play_billing") -> "Google Play"
                            payment.providerReference.contains("stripe", ignoreCase = true) -> "Stripe"
                            else -> "Directo"
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChispaStatusBadge(payment.status, NoirSurface, badgeColor)
                            ChispaStatusBadge(providerLabel, NoirSurface, SilverMuted)
                        }
                        Text(
                            text = "Usuario: ${payment.userId.take(12)}… · Ref: ${payment.providerReference.take(36)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                        if (payment.status == "pending_verification") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onVerifyPayment(payment.userId, payment, "verified") },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = NoirSurface),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Verificar y activar", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onVerifyPayment(payment.userId, payment, "failed") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Rechazar", color = CrimsonError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSeriesTab(
    seriesList: List<Series>,
    microDramas: List<MicroDrama>,
    onSaveSeries: (Series, Boolean) -> Unit,
    onSaveMicroDrama: (MicroDrama, Boolean) -> Unit,
    onDeleteMicroDrama: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Drama") }
    var posterUrl by remember { mutableStateOf("") }

    var editingSeriesId by remember { mutableStateOf<String?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editDescription by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editCast by remember { mutableStateOf("") }
    var editPosterUrl by remember { mutableStateOf("") }
    var editSeriesError by remember { mutableStateOf<String?>(null) }

    var mdTitle by remember { mutableStateOf("") }
    var mdVideoUrl by remember { mutableStateOf("") }
    var mdDescription by remember { mutableStateOf("") }
    var mdGenre by remember { mutableStateOf("Drama") }
    var mdDurationSec by remember { mutableStateOf("90") }
    var mdThumbUrl by remember { mutableStateOf("") }
    var mdError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, NoirBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nueva Serie", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Sinopsis") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Categoría") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = posterUrl, onValueChange = { posterUrl = it }, label = { Text("URL portada HTTPS (opcional)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (title.isNotBlank() && description.isNotBlank()) {
                                onSaveSeries(
                                    Series(
                                        id = "series_${System.currentTimeMillis()}",
                                        title = title.trim(),
                                        description = description.trim(),
                                        category = category.trim().ifBlank { "Drama" },
                                        posterUrl = posterUrl.trim().ifBlank { null },
                                        posterKey = "img_poster_cenizas",
                                        status = "coming_soon",
                                        visibility = "public",
                                        episodeCount = 0L,
                                        popularityScore = 0L,
                                        featuredRank = (seriesList.size + 1).toLong()
                                    ),
                                    true
                                )
                                title = ""
                                description = ""
                                posterUrl = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Crear serie en Firestore")
                    }
                }
            }
        }

        items(seriesList, key = { it.id }) { s ->
            val isEditing = editingSeriesId == s.id
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                border = BorderStroke(1.dp, NoirBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, modifier = Modifier.weight(1f))
                        ChispaStatusBadge(s.status, NoirSurface, if (s.isPlayable) EmeraldSuccess else VipGold)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = {
                            val nextVis = if (s.visibility == "public") "hidden" else "public"
                            onSaveSeries(s.copy(visibility = nextVis), false)
                        }) {
                            Text(if (s.visibility == "public") "Ocultar" else "Hacer pública")
                        }
                        OutlinedButton(onClick = {
                            val nextStatus = if (s.status == "published") "coming_soon" else "published"
                            onSaveSeries(s.copy(status = nextStatus), false)
                        }) {
                            Text(if (s.status == "published") "Marcar próximamente" else "Publicar")
                        }
                        OutlinedButton(onClick = {
                            editSeriesError = null
                            if (isEditing) {
                                editingSeriesId = null
                            } else {
                                editingSeriesId = s.id
                                editTitle = s.title
                                editDescription = s.description
                                editCategory = s.category
                                editCast = s.castSummary
                                editPosterUrl = s.posterUrl.orEmpty()
                            }
                        }) {
                            Text(if (isEditing) "Cerrar edición" else "Editar ficha")
                        }
                    }

                    if (isEditing) {
                        OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = editDescription, onValueChange = { editDescription = it }, label = { Text("Sinopsis") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = editCategory, onValueChange = { editCategory = it }, label = { Text("Categoría") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = editCast, onValueChange = { editCast = it }, label = { Text("Reparto / Personajes") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = editPosterUrl, onValueChange = { editPosterUrl = it }, label = { Text("URL portada HTTPS") }, modifier = Modifier.fillMaxWidth())
                        if (editSeriesError != null) {
                            Text(editSeriesError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                        }
                        Button(
                            onClick = {
                                val cleanPoster = editPosterUrl.trim()
                                if (cleanPoster.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanPoster)) {
                                    editSeriesError = "La URL de portada debe ser HTTPS válido."
                                } else if (editTitle.isBlank()) {
                                    editSeriesError = "El título no puede estar vacío."
                                } else {
                                    onSaveSeries(
                                        s.copy(
                                            title = editTitle.trim(),
                                            description = editDescription.trim().ifBlank { s.description },
                                            category = editCategory.trim().ifBlank { "Drama" },
                                            castSummary = editCast.trim(),
                                            posterUrl = cleanPoster.ifBlank { null }
                                        ),
                                        false
                                    )
                                    editingSeriesId = null
                                    editSeriesError = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Guardar ficha de serie", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Gestión directa de colección /microdramas
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_microdramas_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nuevo MicroDrama (/microdramas)", style = MaterialTheme.typography.titleLarge, color = VipGold)
                    OutlinedTextField(value = mdTitle, onValueChange = { mdTitle = it; mdError = null }, label = { Text("Título del MicroDrama") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mdVideoUrl, onValueChange = { mdVideoUrl = it; mdError = null }, label = { Text("URL vídeo HTTPS (.mp4 / .m3u8)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mdDescription, onValueChange = { mdDescription = it; mdError = null }, label = { Text("Descripción") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mdGenre, onValueChange = { mdGenre = it }, label = { Text("Género") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mdDurationSec, onValueChange = { mdDurationSec = it.filter(Char::isDigit) }, label = { Text("Duración (s)") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = mdThumbUrl, onValueChange = { mdThumbUrl = it; mdError = null }, label = { Text("Miniatura HTTPS (opcional)") }, modifier = Modifier.fillMaxWidth())
                    if (mdError != null) {
                        Text(mdError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                    }
                    Button(
                        onClick = {
                            val cleanUrl = mdVideoUrl.trim()
                            val cleanThumb = mdThumbUrl.trim().ifBlank { null }
                            when {
                                mdTitle.isBlank() -> mdError = "El título del MicroDrama es obligatorio."
                                !ChispaCdnValidator.isValidHttpsUrl(cleanUrl) -> mdError = "Introduce una URL HTTPS válida para el vídeo."
                                cleanThumb != null && !ChispaCdnValidator.isValidHttpsUrl(cleanThumb) -> mdError = "La miniatura debe ser HTTPS válida."
                                else -> {
                                    val dur = (mdDurationSec.toLongOrNull() ?: 90L).coerceIn(5L, 3600L)
                                    val cat = mdGenre.trim().ifBlank { "Drama" }
                                    onSaveMicroDrama(
                                        MicroDrama(
                                            id = "microdrama_${System.currentTimeMillis()}",
                                            title = mdTitle.trim(),
                                            videoUrl = cleanUrl,
                                            description = mdDescription.trim().ifBlank { mdTitle.trim() },
                                            genre = cat,
                                            category = cat,
                                            thumbnailUrl = cleanThumb,
                                            durationSeconds = dur,
                                            metadata = MicroDramaMetadata(durationSeconds = dur, aspectRatio = "9:16"),
                                            visibility = "public"
                                        ),
                                        true
                                    )
                                    mdTitle = ""
                                    mdVideoUrl = ""
                                    mdDescription = ""
                                    mdThumbUrl = ""
                                    mdError = null
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = NoirSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Publicar MicroDrama en tiempo real", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (microDramas.isNotEmpty()) {
            items(microDramas, key = { "admin_md_${it.id}" }) { drama ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(drama.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text("${drama.effectiveCategory} · ${drama.effectiveDurationSeconds}s", style = MaterialTheme.typography.labelSmall, color = VipGold)
                        }
                        IconButton(onClick = { onDeleteMicroDrama(drama.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar MicroDrama", tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEpisodesTab(
    seriesList: List<Series>,
    episodes: List<Episode>,
    onSaveEpisode: (Episode, Boolean) -> Unit
) {
    var editingEpId by remember { mutableStateOf<String?>(null) }
    var videoUrlInput by remember { mutableStateOf("") }
    var subtitlesInput by remember { mutableStateOf("") }
    var coinCostInput by remember { mutableStateOf("20") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showNewEpisodeForm by remember { mutableStateOf(false) }
    var selectedSeriesId by remember(seriesList) { mutableStateOf(seriesList.firstOrNull()?.id.orEmpty()) }
    var newEpNum by remember { mutableStateOf("1") }
    var newEpTitle by remember { mutableStateOf("") }
    var newEpDesc by remember { mutableStateOf("") }
    var newEpDuration by remember { mutableStateOf("90") }
    var newEpVideoUrl by remember { mutableStateOf("") }
    var newEpCoins by remember { mutableStateOf("20") }
    var newEpPremium by remember { mutableStateOf(false) }
    var newEpError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (seriesList.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Nuevo episodio manual", style = MaterialTheme.typography.titleMedium, color = VipGold)
                            OutlinedButton(onClick = { showNewEpisodeForm = !showNewEpisodeForm }) {
                                Text(if (showNewEpisodeForm) "Ocultar" else "+ Crear episodio")
                            }
                        }
                        if (showNewEpisodeForm) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                seriesList.forEach { s ->
                                    OutlinedButton(onClick = {
                                        selectedSeriesId = s.id
                                        val nextNum = (episodes.filter { it.seriesId == s.id }.maxOfOrNull { it.episodeNumber } ?: 0L) + 1L
                                        newEpNum = nextNum.toString()
                                    }) {
                                        Text(
                                            text = s.title,
                                            color = if (selectedSeriesId == s.id) VipGold else SilverMuted
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newEpNum, onValueChange = { newEpNum = it.filter(Char::isDigit) }, label = { Text("Nº Ep.") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = newEpDuration, onValueChange = { newEpDuration = it.filter(Char::isDigit) }, label = { Text("Duración (s)") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = newEpCoins, onValueChange = { newEpCoins = it.filter(Char::isDigit) }, label = { Text("Chispas") }, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = newEpTitle, onValueChange = { newEpTitle = it; newEpError = null }, label = { Text("Título del episodio") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = newEpDesc, onValueChange = { newEpDesc = it }, label = { Text("Sinopsis del episodio") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = newEpVideoUrl, onValueChange = { newEpVideoUrl = it; newEpError = null }, label = { Text("URL vídeo HTTPS (.mp4 / .m3u8, opcional)") }, modifier = Modifier.fillMaxWidth())
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Episodio Premium", color = CrispWhite)
                                Switch(checked = newEpPremium, onCheckedChange = { newEpPremium = it })
                            }
                            if (newEpError != null) {
                                Text(newEpError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                            }
                            Button(
                                onClick = {
                                    val cleanUrl = newEpVideoUrl.trim()
                                    val epNumLong = newEpNum.toLongOrNull() ?: 1L
                                    when {
                                        selectedSeriesId.isBlank() -> newEpError = "Selecciona una serie."
                                        newEpTitle.isBlank() -> newEpError = "El título del episodio es obligatorio."
                                        cleanUrl.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanUrl) ->
                                            newEpError = "La URL de vídeo debe ser HTTPS válida."
                                        else -> {
                                            onSaveEpisode(
                                                Episode(
                                                    id = "${selectedSeriesId}_ep_${epNumLong}_${System.currentTimeMillis()}",
                                                    seriesId = selectedSeriesId,
                                                    episodeNumber = epNumLong.coerceIn(1L, 500L),
                                                    title = newEpTitle.trim(),
                                                    description = newEpDesc.trim().ifBlank { newEpTitle.trim() },
                                                    videoUrl = cleanUrl,
                                                    durationSeconds = (newEpDuration.toLongOrNull() ?: 90L).coerceIn(5L, 3600L),
                                                    premium = newEpPremium,
                                                    coinCost = (newEpCoins.toLongOrNull() ?: 20L).coerceIn(0L, 5000L),
                                                    status = if (cleanUrl.isNotBlank()) "published" else "pending_video",
                                                    visibility = "public"
                                                ),
                                                true
                                            )
                                            newEpTitle = ""
                                            newEpDesc = ""
                                            newEpVideoUrl = ""
                                            newEpError = null
                                            showNewEpisodeForm = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Guardar nuevo episodio en Firestore", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        items(episodes.sortedWith(compareBy({ it.seriesId }, { it.episodeNumber })), key = { it.id }) { ep ->
            val parentTitle = seriesList.firstOrNull { it.id == ep.seriesId }?.title ?: ep.seriesId
            val isEditing = editingEpId == ep.id
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, NoirBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$parentTitle · Ep. ${ep.episodeNumber}: ${ep.title}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChispaStatusBadge(
                            text = if (ep.hasRealVideo) "Vídeo CDN listo" else "Vídeo pendiente",
                            containerColor = NoirSurfaceElevated,
                            contentColor = if (ep.hasRealVideo) EmeraldSuccess else AmberWarning
                        )
                        ChispaStatusBadge(
                            text = if (ep.premium) "Premium (${ep.coinCost} Chispas)" else "Gratuito",
                            containerColor = if (ep.premium) VipGoldDark else NoirSurfaceElevated,
                            contentColor = if (ep.premium) VipGold else CrispWhite
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onSaveEpisode(ep.copy(premium = !ep.premium), false) }) {
                            Text(if (ep.premium) "Hacer gratuito" else "Marcar Premium")
                        }
                        OutlinedButton(onClick = {
                            validationError = null
                            if (isEditing) {
                                editingEpId = null
                            } else {
                                editingEpId = ep.id
                                videoUrlInput = ep.videoUrl
                                subtitlesInput = ep.subtitlesJson
                                coinCostInput = ep.coinCost.toString()
                            }
                        }) {
                            Text(if (isEditing) "Cerrar" else "Editar vídeo/subs")
                        }
                    }

                    if (isEditing) {
                        OutlinedTextField(
                            value = videoUrlInput,
                            onValueChange = {
                                videoUrlInput = it
                                validationError = null
                            },
                            label = { Text("URL de vídeo CDN HTTPS (.m3u8 / .mp4)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = coinCostInput,
                            onValueChange = {
                                coinCostInput = it.filter { ch -> ch.isDigit() }
                                validationError = null
                            },
                            label = { Text("Coste en Chispas (monedas)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(10L, 20L, 30L, 50L).forEach { preset ->
                                OutlinedButton(onClick = { coinCostInput = preset.toString() }) {
                                    Text("$preset")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = subtitlesInput,
                            onValueChange = {
                                subtitlesInput = it
                                validationError = null
                            },
                            label = { Text("JSON subtítulos sincronizados") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (validationError != null) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonError
                            )
                        }
                        Button(
                            onClick = {
                                val trimmedUrl = videoUrlInput.trim()
                                val parsedCoinCost = coinCostInput.toLongOrNull() ?: ep.coinCost
                                when {
                                    trimmedUrl.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(trimmedUrl) ->
                                        validationError = "La URL de vídeo CDN debe comenzar por https:// y ser válida."
                                    !ChispaCdnValidator.isValidSubtitleJson(subtitlesInput) ->
                                        validationError = "El JSON de subtítulos no es válido o tiene tiempos incorrectos."
                                    parsedCoinCost < 0L ->
                                        validationError = "El coste en Chispas no puede ser negativo."
                                    else -> {
                                        onSaveEpisode(
                                            ep.copy(
                                                videoUrl = trimmedUrl,
                                                subtitlesJson = subtitlesInput,
                                                coinCost = parsedCoinCost
                                            ),
                                            false
                                        )
                                        editingEpId = null
                                        validationError = null
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Guardar cambios de episodio")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMonetizationTab(
    config: MonetizationConfig,
    adMetrics: AdTestMetrics,
    onSaveMonetization: (MonetizationConfig) -> Unit
) {
    var testMode by remember(config) { mutableStateOf(config.adsTestMode) }
    var adOnSwitch by remember(config) { mutableStateOf(config.adOnSeriesSwitch) }
    var rewardedEnabled by remember(config) { mutableStateOf(config.rewardedAdsEnabled) }
    var stripeEnabled by remember(config) { mutableStateOf(config.stripeConfigured) }
    var firstActions by remember(config) { mutableStateOf(config.firstInterstitialActions.toString()) }
    var repeatActions by remember(config) { mutableStateOf(config.repeatInterstitialActions.toString()) }
    var monthlyCents by remember(config) { mutableStateOf(config.monthlyPriceCents.toString()) }
    var annualCents by remember(config) { mutableStateOf(config.annualPriceCents.toString()) }
    var episodeCents by remember(config) { mutableStateOf(config.singleEpisodePriceCents.toString()) }
    var dailyRewardedLimit by remember(config) { mutableStateOf(config.dailyRewardedAdLimit.toString()) }
    var defaultCoinCost by remember(config) { mutableStateOf(config.defaultEpisodeCoinCost.toString()) }
    var bannerUnitId by remember(config) { mutableStateOf(config.admobBannerUnitId) }
    var interstitialUnitId by remember(config) { mutableStateOf(config.admobInterstitialUnitId) }
    var rewardedUnitId by remember(config) { mutableStateOf(config.admobRewardedUnitId) }
    var backendVerifyUrl by remember(config) { mutableStateOf(config.backendVerifyUrl) }
    var stripeCheckoutUrl by remember(config) { mutableStateOf(config.stripeCheckoutUrl) }
    var privacyPolicyUrl by remember(config) { mutableStateOf(config.privacyPolicyUrl) }
    var termsOfServiceUrl by remember(config) { mutableStateOf(config.termsOfServiceUrl) }
    var configError by remember { mutableStateOf<String?>(null) }

    val isProductionReady = !testMode &&
        bannerUnitId.trim().isNotBlank() &&
        interstitialUnitId.trim().isNotBlank() &&
        ChispaCdnValidator.isValidHttpsUrl(backendVerifyUrl.trim())

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                border = BorderStroke(
                    1.dp,
                    if (isProductionReady) EmeraldSuccess.copy(alpha = 0.6f) else VipGold.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChispaStatusBadge(
                        text = if (isProductionReady) "ESTADO COMERCIAL: LISTO PARA PRODUCCIÓN" else "ESTADO COMERCIAL: MODO PRUEBA",
                        containerColor = if (isProductionReady) EmeraldSuccess.copy(alpha = 0.2f) else VipGoldDark,
                        contentColor = if (isProductionReady) EmeraldSuccess else VipGold
                    )
                    Text(
                        text = "Acciones contabilizadas: ${adMetrics.countableActions} · Próximo intersticial en ${adMetrics.actionsUntilNextInterstitial} acciones",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispWhite
                    )
                    Text(
                        text = "Impresiones sesión → Banners: ${adMetrics.bannerImpressions} · Intersticiales: ${adMetrics.interstitialImpressions} · Bonificados: ${adMetrics.rewardedPreviewImpressions}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                    Text(
                        text = "Bloqueo en reproducción: ${if (adMetrics.isPlaybackLocked) "ACTIVO (vídeo/cuenta atrás protegidos)" else "Libre (fuera de reproductor)"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (adMetrics.isPlaybackLocked) EmeraldSuccess else AmberWarning
                    )
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Anuncios en Modo Prueba", color = CrispWhite)
                Switch(checked = testMode, onCheckedChange = { testMode = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Anuncio al cambiar de serie", color = CrispWhite)
                Switch(checked = adOnSwitch, onCheckedChange = { adOnSwitch = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Anuncios bonificados (desbloqueo gratis)", color = CrispWhite)
                Switch(checked = rewardedEnabled, onCheckedChange = { rewardedEnabled = it })
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = firstActions, onValueChange = { firstActions = it }, label = { Text("Acciones 1er intersticial") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = repeatActions, onValueChange = { repeatActions = it }, label = { Text("Acciones intersticiales siguientes") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = monthlyCents, onValueChange = { monthlyCents = it }, label = { Text("Precio mensual (céntimos EUR)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = annualCents, onValueChange = { annualCents = it }, label = { Text("Precio anual (céntimos EUR)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = episodeCents, onValueChange = { episodeCents = it }, label = { Text("Precio episodio suelto (céntimos EUR)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = dailyRewardedLimit, onValueChange = { dailyRewardedLimit = it.filter(Char::isDigit) }, label = { Text("Límite diario de anuncios bonificados") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = defaultCoinCost, onValueChange = { defaultCoinCost = it.filter(Char::isDigit) }, label = { Text("Coste base episodio en Chispas") }, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(12.dp))
            Text("Unidades AdMob de Producción", style = MaterialTheme.typography.titleMedium, color = VipGold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = bannerUnitId, onValueChange = { bannerUnitId = it }, label = { Text("AdMob Banner Unit ID (ca-app-pub-...)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = interstitialUnitId, onValueChange = { interstitialUnitId = it }, label = { Text("AdMob Intersticial Unit ID (ca-app-pub-...)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = rewardedUnitId, onValueChange = { rewardedUnitId = it }, label = { Text("AdMob Bonificado Unit ID (ca-app-pub-...)") }, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(12.dp))
            Text("Backend de Cobros y Stripe Web", style = MaterialTheme.typography.titleMedium, color = VipGold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = backendVerifyUrl,
                onValueChange = {
                    backendVerifyUrl = it
                    configError = null
                },
                label = { Text("URL HTTPS Cloud Function verifyGooglePlayPurchase") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Habilitar Stripe Checkout web", color = CrispWhite)
                Switch(checked = stripeEnabled, onCheckedChange = { stripeEnabled = it })
            }
            OutlinedTextField(
                value = stripeCheckoutUrl,
                onValueChange = {
                    stripeCheckoutUrl = it
                    configError = null
                },
                label = { Text("URL HTTPS Stripe Checkout (opcional)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text("Enlaces Legales (Google Play)", style = MaterialTheme.typography.titleMedium, color = VipGold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = privacyPolicyUrl,
                onValueChange = {
                    privacyPolicyUrl = it
                    configError = null
                },
                label = { Text("URL Política de Privacidad HTTPS") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = termsOfServiceUrl,
                onValueChange = {
                    termsOfServiceUrl = it
                    configError = null
                },
                label = { Text("URL Términos de Uso HTTPS") },
                modifier = Modifier.fillMaxWidth()
            )
            if (configError != null) {
                Spacer(Modifier.height(6.dp))
                Text(configError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val trimmedVerify = backendVerifyUrl.trim()
                    val trimmedStripe = stripeCheckoutUrl.trim()
                    val trimmedPrivacy = privacyPolicyUrl.trim()
                    val trimmedTerms = termsOfServiceUrl.trim()
                    when {
                        trimmedVerify.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(trimmedVerify) ->
                            configError = "La URL del backend de verificación debe empezar por https://."
                        trimmedStripe.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(trimmedStripe) ->
                            configError = "La URL de Stripe Checkout debe empezar por https://."
                        trimmedPrivacy.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(trimmedPrivacy) ->
                            configError = "La URL de Política de Privacidad debe empezar por https://."
                        trimmedTerms.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(trimmedTerms) ->
                            configError = "La URL de Términos de Uso debe empezar por https://."
                        else -> {
                            configError = null
                            onSaveMonetization(
                                config.copy(
                                    adsTestMode = testMode,
                                    adOnSeriesSwitch = adOnSwitch,
                                    rewardedAdsEnabled = rewardedEnabled,
                                    stripeConfigured = stripeEnabled,
                                    firstInterstitialActions = firstActions.toLongOrNull() ?: 5L,
                                    repeatInterstitialActions = repeatActions.toLongOrNull() ?: 20L,
                                    monthlyPriceCents = monthlyCents.toLongOrNull() ?: 499L,
                                    annualPriceCents = annualCents.toLongOrNull() ?: 3999L,
                                    singleEpisodePriceCents = episodeCents.toLongOrNull() ?: 99L,
                                    dailyRewardedAdLimit = (dailyRewardedLimit.toLongOrNull() ?: 5L).coerceIn(1L, 50L),
                                    defaultEpisodeCoinCost = (defaultCoinCost.toLongOrNull() ?: 20L).coerceAtLeast(1L),
                                    admobBannerUnitId = bannerUnitId.trim(),
                                    admobInterstitialUnitId = interstitialUnitId.trim(),
                                    admobRewardedUnitId = rewardedUnitId.trim(),
                                    backendVerifyUrl = trimmedVerify,
                                    stripeCheckoutUrl = trimmedStripe,
                                    privacyPolicyUrl = trimmedPrivacy,
                                    termsOfServiceUrl = trimmedTerms
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Guardar configuración")
            }
        }
        item {
            Text("Ubicaciones configuradas (AdMob-Ready Test IDs)", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
        }
        items(AdPlacement.entries, key = { it.placementId }) { placement ->
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, NoirBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${placement.format.label} · ${placement.placementId}", style = MaterialTheme.typography.labelLarge, color = VipGold)
                    Text(placement.description, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                    Text("Test Unit ID: ${placement.testAdUnitId}", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    uiState: ChispaUiState,
    onToggleUserBlocked: (UserProfile, Boolean) -> Unit
) {
    var userSearch by remember { mutableStateOf("") }
    val filteredUsers = remember(uiState.adminUsers, userSearch) {
        if (userSearch.isBlank()) uiState.adminUsers
        else {
            val q = userSearch.trim().lowercase()
            uiState.adminUsers.filter {
                it.displayName.lowercase().contains(q) ||
                    (it.email ?: "").lowercase().contains(q) ||
                    it.role.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = userSearch,
                onValueChange = { userSearch = it },
                label = { Text("Buscar usuarios por nombre, correo o rol...") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filteredUsers.isEmpty()) {
            item {
                Text("No hay usuarios que coincidan todavía.", color = SilverMuted)
            }
        } else {
            items(filteredUsers, key = { it.userId }) { user ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, if (user.blocked) CrimsonError.copy(alpha = 0.6f) else NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(user.displayName.ifBlank { "Usuario sin nombre" }, style = MaterialTheme.typography.titleMedium, color = CrispWhite, modifier = Modifier.weight(1f))
                            ChispaStatusBadge("Rol: ${user.role}", NoirSurfaceElevated, VipGold)
                        }
                        Text(user.email ?: "Sin email", style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            if (user.blocked) {
                                ChispaStatusBadge("BLOQUEADO", CrimsonError.copy(alpha = 0.2f), CrimsonError)
                            } else {
                                ChispaStatusBadge("ACTIVO", EmeraldSuccess.copy(alpha = 0.16f), EmeraldSuccess)
                            }
                            if (user.role != "admin") {
                                OutlinedButton(onClick = { onToggleUserBlocked(user, !user.blocked) }) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = if (user.blocked) EmeraldSuccess else CrimsonError)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (user.blocked) "Desbloquear" else "Bloquear", color = if (user.blocked) EmeraldSuccess else CrimsonError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminModerationTab(
    reports: List<ContentReport>,
    onResolveReport: (ContentReport, String, String, Boolean) -> Unit
) {
    val sortedReports = remember(reports) {
        reports.sortedWith(
            compareBy<ContentReport> { if (it.status == "open") 0 else 1 }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_moderation_list")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = VipGold)
                Text(
                    text = "${stringResource(R.string.moderation_tab_title)} (${sortedReports.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
            }
        }

        if (sortedReports.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.moderation_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(sortedReports, key = { it.id }) { report ->
                var note by remember(report.id, report.resolutionNote) {
                    mutableStateOf(report.resolutionNote)
                }
                val statusColor = when (report.status) {
                    "open" -> AmberWarning
                    "hidden" -> CrimsonError
                    "resolved" -> EmeraldSuccess
                    else -> SilverMuted
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("moderation_report_card_${report.id}")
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
                            Text(
                                text = "${report.targetType.uppercase()} · ${report.targetTitle.ifBlank { report.targetId }}",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                modifier = Modifier.weight(1f)
                            )
                            ChispaStatusBadge(report.status.uppercase(), NoirSurface, statusColor)
                        }
                        Text(
                            text = report.reason,
                            style = MaterialTheme.typography.labelLarge,
                            color = VipGold
                        )
                        if (report.details.isNotBlank()) {
                            Text(
                                text = report.details,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrispWhite
                            )
                        }
                        Text(
                            text = "ID: ${report.targetId} · Reporter: ${report.reporterUid.take(12).ifBlank { "usuario" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )

                        if (report.status == "open") {
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("Nota de moderación") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("moderation_note_input_${report.id}")
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onResolveReport(report, "hidden", note.trim(), true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("moderation_hide_resolve_${report.id}")
                                ) {
                                    Text(stringResource(R.string.moderation_hide_resolve), fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onResolveReport(report, "resolved", note.trim(), false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("moderation_resolve_${report.id}")
                                    ) {
                                        Text(stringResource(R.string.moderation_resolve), color = EmeraldSuccess)
                                    }
                                    OutlinedButton(
                                        onClick = { onResolveReport(report, "dismissed", note.trim(), false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("moderation_dismiss_${report.id}")
                                    ) {
                                        Text(stringResource(R.string.moderation_dismiss), color = SilverMuted)
                                    }
                                }
                            }
                        } else if (report.resolutionNote.isNotBlank()) {
                            Text(
                                text = report.resolutionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

