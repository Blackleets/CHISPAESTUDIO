package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CHISPA_CATALOG_GENRES
import com.example.model.ChispaCdnValidator
import com.example.model.CharacterSheet
import com.example.model.ExternalMediaProviderConfig
import com.example.model.SeriesBible
import com.example.model.StudioBrief
import com.example.model.StudioEpisodeDraft
import com.example.model.StudioProject
import com.example.model.StudioSerialization
import com.example.model.StudioWorkflowStatus
import com.example.model.UiState
import com.example.ui.components.ChispaStatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark
import com.example.viewmodel.ChispaUiState

@Composable
fun AiSeriesStudioTab(
    uiState: ChispaUiState,
    onObserveEpisodes: (String) -> Unit,
    onClearAiStatus: () -> Unit,
    onCreateSeriesWithAi: (StudioBrief, (StudioProject) -> Unit) -> Unit,
    onSaveBible: (StudioProject, SeriesBible) -> Unit,
    onSaveProviders: (StudioProject, ExternalMediaProviderConfig) -> Unit,
    onGenerateNextEpisode: (StudioProject, Int, String, Boolean) -> Unit,
    onSaveEpisodeDraft: (StudioEpisodeDraft, String?, String?, Boolean) -> Unit,
    onApproveOrRejectScript: (StudioEpisodeDraft, Boolean) -> Unit,
    onRegenerateScene: (StudioProject, StudioEpisodeDraft, Int, String, Boolean) -> Unit,
    onRewriteEpisode: (StudioProject, StudioEpisodeDraft, String, Boolean) -> Unit,
    onLoadScriptVersions: (String, String) -> Unit,
    onRestoreScriptVersion: (String, StudioEpisodeDraft, com.example.model.ScriptVersionRecord) -> Unit,
    onExportScript: (StudioProject, StudioEpisodeDraft) -> Unit,
    onExportProductionPack: (StudioProject, StudioEpisodeDraft) -> Unit = { _, _ -> },
    onDispatchSceneMedia: (StudioProject, StudioEpisodeDraft, com.example.model.StudioScene, String) -> Unit = { _, _, _, _ -> },
    onSaveProjectDetails: (StudioProject) -> Unit = {},
    onPreviewEpisode: (StudioProject, StudioEpisodeDraft) -> Unit,
    onPublishEpisode: (StudioProject, StudioEpisodeDraft, Boolean) -> Unit
) {
    var selectedProjectId by remember {
        mutableStateOf<String?>(null)
    }
    val selectedProject = uiState.studioProjects.firstOrNull { it.projectId == selectedProjectId }
        ?: uiState.studioProjects.firstOrNull()

    LaunchedEffect(selectedProject?.projectId) {
        selectedProject?.projectId?.let { onObserveEpisodes(it) }
    }

    var showCreateWizard by remember { mutableStateOf(false) }
    var showBibleDialog by remember { mutableStateOf(false) }
    var showProvidersDialog by remember { mutableStateOf(false) }
    var showProjectPosterDialog by remember { mutableStateOf(false) }
    var showProductionPlaybookDialog by remember { mutableStateOf(false) }
    var showGenerateNextEpDialog by remember { mutableStateOf(false) }
    var editingScriptEpisodeId by remember { mutableStateOf<String?>(null) }
    var expandedProductionEpId by remember { mutableStateOf<String?>(null) }

    val projectEpisodes = selectedProject?.let {
        uiState.studioEpisodesByProject[it.projectId].orEmpty().sortedBy { ep -> ep.episodeNumber }
    } ?: emptyList()

    val editingScriptEpisode = editingScriptEpisodeId?.let { epId ->
        projectEpisodes.firstOrNull { it.id == epId }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_series_studio_tab")
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VipGold)
                            Text("AI SERIES STUDIO", style = MaterialTheme.typography.titleLarge, color = CrispWhite, fontWeight = FontWeight.ExtraBold)
                        }
                        ChispaStatusBadge("SOLO PROPIETARIO", VipGoldDark, VipGold)
                    }
                    Text(
                        text = "Estudio privado con Gemini (Firebase AI Logic + Biblia persistente). Genera conceptos, arcos, guiones, planos y prepara la producción audiovisual 9:16.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted
                    )
                    Button(
                        onClick = {
                            onClearAiStatus()
                            showCreateWizard = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("studio_create_series_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("+ CREAR NUEVA SERIE", fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = { showProductionPlaybookDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp), tint = VipGold)
                        Spacer(Modifier.width(6.dp))
                        Text("Cómo producir vídeos reales 9:16 y pasar a Prueba Interna", color = CrispWhite)
                    }
                }
            }
        }

        // Honest Gemini execution status
        when (val aiState = uiState.aiStudioState) {
            is UiState.Loading -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurface),
                        border = BorderStroke(1.dp, VipGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(color = VipGold, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("Generando biblia y guion profesional con Firebase AI...", color = CrispWhite)
                        }
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CrimsonError.copy(alpha = 0.16f)),
                        border = BorderStroke(1.dp, CrimsonError),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Error de generación IA", style = MaterialTheme.typography.titleMedium, color = CrimsonError)
                            Text(aiState.message, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                        }
                    }
                }
            }
            is UiState.Success -> {
                if (aiState.data.isNotBlank()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = EmeraldSuccess.copy(alpha = 0.14f)),
                            border = BorderStroke(1.dp, EmeraldSuccess),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(aiState.data, color = CrispWhite, modifier = Modifier.padding(14.dp))
                        }
                    }
                }
            }
        }

        if (uiState.studioProjects.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No tienes series en AI Series Studio todavía. Pulsa «+ CREAR NUEVA SERIE» para generar tu primera producción con IA.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            item {
                Text("Proyectos en Studio (${uiState.studioProjects.size})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.studioProjects.forEach { proj ->
                        FilterChip(
                            selected = selectedProject?.projectId == proj.projectId,
                            onClick = { selectedProjectId = proj.projectId },
                            label = { Text(proj.title.ifBlank { proj.provisionalTitle }) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaRed,
                                selectedLabelColor = CrispWhite
                            )
                        )
                    }
                }
            }

            if (selectedProject != null) {
                val bible = StudioSerialization.decodeBible(selectedProject.seriesBibleJson)
                val seasonArc = StudioSerialization.decodeSeasonArc(selectedProject.seasonArcJson)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurface),
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(selectedProject.title, style = MaterialTheme.typography.headlineSmall, color = CrispWhite, modifier = Modifier.weight(1f))
                                ChispaStatusBadge(selectedProject.genre, VipGoldDark, VipGold)
                            }
                            Text(selectedProject.concept.ifBlank { selectedProject.synopsis }, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
                            if (selectedProject.narrativeHook.isNotBlank()) {
                                Text("Gancho: ${selectedProject.narrativeHook}", style = MaterialTheme.typography.labelLarge, color = VipGold)
                            }
                            if (selectedProject.mainConflict.isNotBlank()) {
                                Text("Conflicto central: ${selectedProject.mainConflict}", style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                            }
                            if (seasonArc.isNotEmpty()) {
                                Text(
                                    text = "Temporada: " + seasonArc.joinToString(" → ") { "${it.phaseTitle} (${it.episodeRange})" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess
                                )
                            }
                            Text(
                                text = "Biblia: ${bible.characters.size} personajes · ${bible.locations.size} escenarios · ${bible.secrets.size} secretos · ${bible.pendingPlotThreads.size} tramas activas",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { showBibleDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Book, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Biblia")
                                }
                                OutlinedButton(
                                    onClick = { showProvidersDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("APIs Media")
                                }
                                OutlinedButton(
                                    onClick = { showProjectPosterDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Portada")
                                }
                            }
                            Button(
                                onClick = { showGenerateNextEpDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = NoirSurface),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.MovieCreation, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Generar siguiente episodio con Biblia IA", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Gestor de Episodios (${projectEpisodes.size}/${selectedProject.plannedEpisodes})",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )
                }

                items(projectEpisodes, key = { it.id }) { ep ->
                    StudioEpisodeCard(
                        project = selectedProject,
                        episode = ep,
                        isProductionExpanded = expandedProductionEpId == ep.id,
                        onToggleProductionExpand = {
                            expandedProductionEpId = if (expandedProductionEpId == ep.id) null else ep.id
                        },
                        onEditScript = {
                            onLoadScriptVersions(selectedProject.projectId, ep.id)
                            editingScriptEpisodeId = ep.id
                        },
                        onExportProductionPack = {
                            onExportProductionPack(selectedProject, ep)
                        },
                        onSaveProduction = { updated ->
                            onSaveEpisodeDraft(updated, null, null, false)
                        },
                        onPreview = { onPreviewEpisode(selectedProject, ep) },
                        onTogglePublish = {
                            val isPub = ep.workflowStatus == StudioWorkflowStatus.PUBLISHED.firestoreValue
                            onPublishEpisode(selectedProject, ep, !isPub)
                        }
                    )
                }
            }
        }
    }

    if (showCreateWizard) {
        StudioCreateSeriesDialog(
            onDismiss = { showCreateWizard = false },
            onSubmit = { brief ->
                showCreateWizard = false
                onCreateSeriesWithAi(brief) { created ->
                    selectedProjectId = created.projectId
                }
            }
        )
    }

    if (showBibleDialog && selectedProject != null) {
        StudioBibleDialog(
            project = selectedProject,
            onDismiss = { showBibleDialog = false },
            onSave = { updatedBible ->
                onSaveBible(selectedProject, updatedBible)
                showBibleDialog = false
            }
        )
    }

    if (showProvidersDialog && selectedProject != null) {
        StudioProvidersDialog(
            project = selectedProject,
            onDismiss = { showProvidersDialog = false },
            onSave = { cfg ->
                onSaveProviders(selectedProject, cfg)
                showProvidersDialog = false
            }
        )
    }

    if (showGenerateNextEpDialog && selectedProject != null) {
        val suggestedEp = (projectEpisodes.maxOfOrNull { it.episodeNumber }?.toInt() ?: 0) + 1
        StudioGenerateNextEpisodeDialog(
            suggestedEpisodeNumber = suggestedEp,
            existingEpisodes = projectEpisodes,
            onDismiss = { showGenerateNextEpDialog = false },
            onGenerate = { epNum, notes, allowOverride ->
                showGenerateNextEpDialog = false
                onGenerateNextEpisode(selectedProject, epNum, notes, allowOverride)
            }
        )
    }

    if (editingScriptEpisode != null && selectedProject != null) {
        ScriptEditorDialog(
            project = selectedProject,
            episode = editingScriptEpisode,
            versions = uiState.scriptVersions,
            isAiBusy = uiState.aiStudioState is UiState.Loading,
            onDismiss = { editingScriptEpisodeId = null },
            onSaveManual = { updated, note, allowOverride ->
                onSaveEpisodeDraft(updated, "Edición manual", note, allowOverride)
            },
            onApproveOrReject = { approved ->
                onApproveOrRejectScript(editingScriptEpisode, approved)
            },
            onRegenerateScene = { sceneNumber, instr, allowOverride ->
                onRegenerateScene(selectedProject, editingScriptEpisode, sceneNumber, instr, allowOverride)
            },
            onRewriteEpisode = { instr, allowOverride ->
                onRewriteEpisode(selectedProject, editingScriptEpisode, instr, allowOverride)
            },
            onRestoreVersion = { ver ->
                onRestoreScriptVersion(selectedProject.projectId, editingScriptEpisode, ver)
            },
            onExportScript = {
                onExportScript(selectedProject, editingScriptEpisode)
            },
            onDispatchSceneMedia = { scene, mediaKind ->
                onDispatchSceneMedia(selectedProject, editingScriptEpisode, scene, mediaKind)
            }
        )
    }

    if (showProjectPosterDialog && selectedProject != null) {
        StudioProjectPosterDialog(
            project = selectedProject,
            onDismiss = { showProjectPosterDialog = false },
            onSave = { updatedProj ->
                onSaveProjectDetails(updatedProj)
                showProjectPosterDialog = false
            }
        )
    }

    if (showProductionPlaybookDialog) {
        StudioProductionPlaybookDialog(
            onDismiss = { showProductionPlaybookDialog = false }
        )
    }
}

@Composable
private fun StudioEpisodeCard(
    project: StudioProject,
    episode: StudioEpisodeDraft,
    isProductionExpanded: Boolean,
    onToggleProductionExpand: () -> Unit,
    onEditScript: () -> Unit,
    onExportProductionPack: () -> Unit,
    onSaveProduction: (StudioEpisodeDraft) -> Unit,
    onPreview: () -> Unit,
    onTogglePublish: () -> Unit
) {
    val context = LocalContext.current
    val statusEnum = StudioWorkflowStatus.fromValue(episode.workflowStatus)
    val isPublished = statusEnum == StudioWorkflowStatus.PUBLISHED
    val scenesCount = remember(episode.scenesJson) { StudioSerialization.decodeScenes(episode.scenesJson).size }

    var videoUrlInput by remember(episode.id, episode.videoUrl) { mutableStateOf(episode.videoUrl) }
    var coinCostInput by remember(episode.id, episode.coinCost) { mutableStateOf(episode.coinCost.toString()) }
    var durationInput by remember(episode.id, episode.durationSeconds) { mutableStateOf(episode.durationSeconds.toString()) }
    var scheduledInput by remember(episode.id, episode.scheduledAt) { mutableStateOf(episode.scheduledAt) }
    var isPremium by remember(episode.id, episode.premium) { mutableStateOf(episode.premium) }
    var selectedWorkflow by remember(episode.id, episode.workflowStatus) { mutableStateOf(statusEnum) }
    var prodError by remember { mutableStateOf<String?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            videoUrlInput = uri.toString()
            prodError = null
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurface),
        border = BorderStroke(1.dp, if (episode.scriptApproved) EmeraldSuccess.copy(alpha = 0.55f) else NoirBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Ep. ${episode.episodeNumber} · ${episode.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite,
                    modifier = Modifier.weight(1f)
                )
                ChispaStatusBadge(
                    text = statusEnum.displayLabel,
                    containerColor = NoirSurfaceElevated,
                    contentColor = when (statusEnum) {
                        StudioWorkflowStatus.PUBLISHED -> EmeraldSuccess
                        StudioWorkflowStatus.PENDING_APPROVAL -> VipGold
                        StudioWorkflowStatus.IN_PRODUCTION -> AmberWarning
                        StudioWorkflowStatus.DRAFT -> SilverMuted
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ChispaStatusBadge(
                    text = if (episode.premium) "Premium (${episode.coinCost} Chispas)" else "Gratuito",
                    containerColor = if (episode.premium) VipGoldDark else NoirSurfaceElevated,
                    contentColor = if (episode.premium) VipGold else CrispWhite
                )
                ChispaStatusBadge(
                    text = if (episode.videoUrl.isNotBlank()) "Vídeo listo" else "Sin vídeo real",
                    containerColor = NoirSurfaceElevated,
                    contentColor = if (episode.videoUrl.isNotBlank()) EmeraldSuccess else AmberWarning
                )
                ChispaStatusBadge(
                    text = "$scenesCount escenas · ${episode.durationSeconds}s",
                    containerColor = NoirSurfaceElevated,
                    contentColor = SilverMuted
                )
                if (episode.scriptApproved) {
                    ChispaStatusBadge("Guion Aprobado", EmeraldSuccess.copy(alpha = 0.2f), EmeraldSuccess)
                }
            }

            if (episode.openingHook.isNotBlank()) {
                Text("Gancho 0-5s: ${episode.openingHook}", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onEditScript, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Guion")
                }
                OutlinedButton(onClick = onPreview, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Previsualizar")
                }
                OutlinedButton(onClick = onExportProductionPack, modifier = Modifier.weight(1f)) {
                    Text("Pack JSON")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onToggleProductionExpand, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isProductionExpanded) "Cerrar prod." else "Vídeo / Estreno")
                }
                Button(
                    onClick = onTogglePublish,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPublished) NoirSurfaceElevated else EmeraldSuccess,
                        contentColor = if (isPublished) CrispWhite else NoirSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPublished) "Despublicar" else "Publicar", fontWeight = FontWeight.Bold)
                }
            }

            if (isProductionExpanded) {
                Surface(
                    color = NoirSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Producción audiovisual y estado", style = MaterialTheme.typography.labelLarge, color = VipGold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                StudioWorkflowStatus.DRAFT,
                                StudioWorkflowStatus.IN_PRODUCTION,
                                StudioWorkflowStatus.PENDING_APPROVAL
                            ).forEach { stage ->
                                FilterChip(
                                    selected = selectedWorkflow == stage,
                                    onClick = { selectedWorkflow = stage },
                                    label = { Text(stage.displayLabel) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = videoUrlInput,
                            onValueChange = { videoUrlInput = it; prodError = null },
                            label = { Text("URL vídeo HTTPS CDN (.mp4 / .m3u8) o vídeo local") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Seleccionar vídeo local (Photo Picker sin permisos)")
                        }
                        if (videoUrlInput.startsWith("content://")) {
                            Text(
                                text = "Vídeo local vinculado para previsualización en este dispositivo. Sube el archivo a tu CDN HTTPS antes del estreno multi-dispositivo.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = durationInput,
                                onValueChange = { durationInput = it.filter(Char::isDigit) },
                                label = { Text("Duración (s)") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = coinCostInput,
                                onValueChange = { coinCostInput = it.filter(Char::isDigit) },
                                label = { Text("Monedas") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = scheduledInput,
                            onValueChange = { scheduledInput = it },
                            label = { Text("Fecha estreno programado (ej. 2026-06-15 20:00)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Episodio Premium (pago por monedas / VIP)", color = CrispWhite)
                            Switch(checked = isPremium, onCheckedChange = { isPremium = it })
                        }

                        if (prodError != null) {
                            Text(prodError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                        }

                        Button(
                            onClick = {
                                val trimmedUrl = videoUrlInput.trim()
                                val validMedia = trimmedUrl.isBlank() ||
                                    ChispaCdnValidator.isValidHttpsUrl(trimmedUrl) ||
                                    trimmedUrl.startsWith("content://")
                                if (!validMedia) {
                                    prodError = "La URL debe ser https:// válida o provenir del selector local de vídeo."
                                } else {
                                    onSaveProduction(
                                        episode.copy(
                                            videoUrl = trimmedUrl,
                                            durationSeconds = (durationInput.toLongOrNull() ?: episode.durationSeconds).coerceIn(15L, 3600L),
                                            coinCost = (coinCostInput.toLongOrNull() ?: episode.coinCost).coerceAtLeast(0L),
                                            premium = isPremium,
                                            scheduledAt = scheduledInput.trim(),
                                            workflowStatus = selectedWorkflow.firestoreValue
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Guardar producción", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioCreateSeriesDialog(
    onDismiss: () -> Unit,
    onSubmit: (StudioBrief) -> Unit
) {
    var simpleMode by remember { mutableStateOf(false) }
    var provisionalTitle by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Drama") }
    var targetAudience by remember { mutableStateOf("Adultos 18-45 amantes de microdramas") }
    var countryMarket by remember { mutableStateOf("España y Latinoamérica") }
    var language by remember { mutableStateOf("Español") }
    var plannedEpisodes by remember { mutableStateOf("10") }
    var episodeDuration by remember { mutableStateOf("90") }
    var visualStyle by remember { mutableStateOf("Cine noir vertical 9:16, contraste intenso y lujo nocturno") }
    var storyType by remember { mutableStateOf("Venganza y secretos corporativos con cliffhangers") }
    var mainCharacters by remember { mutableStateOf("") }
    var dramaticIntensity by remember { mutableStateOf("Muy alta · Giros cada 30 segundos") }
    var desiredEnding by remember { mutableStateOf("Justicia impactante tras revelación oculta") }
    var mainIdea by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoirSurface,
        title = { Text("+ CREAR NUEVA SERIE CON IA", color = CrispWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Modo idea rápida (la IA completa todo)", color = VipGold, style = MaterialTheme.typography.labelLarge)
                    Switch(checked = simpleMode, onCheckedChange = { simpleMode = it })
                }

                OutlinedTextField(
                    value = mainIdea,
                    onValueChange = { mainIdea = it; errorText = null },
                    label = { Text(if (simpleMode) "Idea básica de la serie *" else "Idea / premisa principal") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Género", style = MaterialTheme.typography.labelLarge, color = SilverMuted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CHISPA_CATALOG_GENRES.forEach { g ->
                        FilterChip(selected = genre == g, onClick = { genre = g }, label = { Text(g) })
                    }
                }

                if (!simpleMode) {
                    OutlinedTextField(value = provisionalTitle, onValueChange = { provisionalTitle = it }, label = { Text("Nombre provisional") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = targetAudience, onValueChange = { targetAudience = it }, label = { Text("Público objetivo") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = countryMarket, onValueChange = { countryMarket = it }, label = { Text("País/Mercado") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Idioma") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = plannedEpisodes, onValueChange = { plannedEpisodes = it.filter(Char::isDigit) }, label = { Text("Nº Episodios") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = episodeDuration, onValueChange = { episodeDuration = it.filter(Char::isDigit) }, label = { Text("Duración ep. (s)") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = visualStyle, onValueChange = { visualStyle = it }, label = { Text("Estilo visual") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = storyType, onValueChange = { storyType = it }, label = { Text("Tipo de historia") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mainCharacters, onValueChange = { mainCharacters = it }, label = { Text("Personajes principales") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dramaticIntensity, onValueChange = { dramaticIntensity = it }, label = { Text("Intensidad dramática") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desiredEnding, onValueChange = { desiredEnding = it }, label = { Text("Final deseado") }, modifier = Modifier.fillMaxWidth())
                }

                if (errorText != null) {
                    Text(errorText!!, color = CrimsonError, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mainIdea.isBlank() && provisionalTitle.isBlank()) {
                        errorText = "Introduce una idea básica o un nombre provisional."
                    } else {
                        onSubmit(
                            StudioBrief(
                                provisionalTitle = provisionalTitle.trim(),
                                genre = genre,
                                targetAudience = targetAudience.trim(),
                                countryMarket = countryMarket.trim(),
                                language = language.trim(),
                                plannedEpisodes = (plannedEpisodes.toIntOrNull() ?: 10).coerceIn(1, 200),
                                episodeDurationSeconds = (episodeDuration.toIntOrNull() ?: 90).coerceIn(30, 600),
                                visualStyle = visualStyle.trim(),
                                storyType = storyType.trim(),
                                mainCharacters = mainCharacters.trim(),
                                dramaticIntensity = dramaticIntensity.trim(),
                                desiredEnding = desiredEnding.trim(),
                                mainIdea = mainIdea.trim(),
                                simpleIdeaMode = simpleMode
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
            ) {
                Text("Generar con IA", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = SilverMuted) }
        }
    )
}

@Composable
private fun StudioBibleDialog(
    project: StudioProject,
    onDismiss: () -> Unit,
    onSave: (SeriesBible) -> Unit
) {
    val initial = remember(project.seriesBibleJson) { StudioSerialization.decodeBible(project.seriesBibleJson) }
    var charactersText by remember(initial) {
        mutableStateOf(
            initial.characters.joinToString("\n") {
                "${it.name} | ${it.role} | ${it.appearance} | ${it.personality} | Secreto: ${it.secret}"
            }
        )
    }
    var locationsText by remember(initial) { mutableStateOf(initial.locations.joinToString("\n")) }
    var chronologyText by remember(initial) { mutableStateOf(initial.chronology.joinToString("\n")) }
    var secretsText by remember(initial) { mutableStateOf(initial.secrets.joinToString("\n")) }
    var eventsText by remember(initial) { mutableStateOf(initial.keyEvents.joinToString("\n")) }
    var pendingThreadsText by remember(initial) { mutableStateOf(initial.pendingPlotThreads.joinToString("\n")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoirSurface,
        title = { Text("Biblia de la Serie · ${project.title}", color = VipGold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "La IA lee esta memoria persistente antes de escribir cada nuevo episodio o escena para mantener coherencia absoluta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
                OutlinedTextField(
                    value = charactersText,
                    onValueChange = { charactersText = it },
                    label = { Text("Personajes (Nombre | Rol | Apariencia | Personalidad | Secreto)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = locationsText, onValueChange = { locationsText = it }, label = { Text("Lugares (1 por línea)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = chronologyText, onValueChange = { chronologyText = it }, label = { Text("Cronología") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = secretsText, onValueChange = { secretsText = it }, label = { Text("Secretos y giros") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = eventsText, onValueChange = { eventsText = it }, label = { Text("Acontecimientos clave") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pendingThreadsText, onValueChange = { pendingThreadsText = it }, label = { Text("Tramas pendientes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedChars = charactersText.lines()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .map { line ->
                            val parts = line.split("|").map { it.trim() }
                            CharacterSheet(
                                name = parts.getOrElse(0) { line },
                                role = parts.getOrElse(1) { "Secundario" },
                                appearance = parts.getOrElse(2) { "" },
                                personality = parts.getOrElse(3) { "" },
                                secret = parts.getOrElse(4) { "" }.removePrefix("Secreto:").trim()
                            )
                        }
                    onSave(
                        initial.copy(
                            characters = parsedChars,
                            locations = locationsText.lines().map { it.trim() }.filter { it.isNotBlank() },
                            chronology = chronologyText.lines().map { it.trim() }.filter { it.isNotBlank() },
                            secrets = secretsText.lines().map { it.trim() }.filter { it.isNotBlank() },
                            keyEvents = eventsText.lines().map { it.trim() }.filter { it.isNotBlank() },
                            pendingPlotThreads = pendingThreadsText.lines().map { it.trim() }.filter { it.isNotBlank() }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
            ) {
                Text("Guardar Biblia")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = SilverMuted) } }
    )
}

@Composable
private fun StudioProvidersDialog(
    project: StudioProject,
    onDismiss: () -> Unit,
    onSave: (ExternalMediaProviderConfig) -> Unit
) {
    val initial = remember(project.externalProvidersJson) { StudioSerialization.decodeProviders(project.externalProvidersJson) }
    var imageProvider by remember(initial) { mutableStateOf(initial.imageProviderName) }
    var imageEndpoint by remember(initial) { mutableStateOf(initial.imageEndpoint) }
    var videoProvider by remember(initial) { mutableStateOf(initial.videoProviderName) }
    var videoEndpoint by remember(initial) { mutableStateOf(initial.videoEndpoint) }
    var voiceProvider by remember(initial) { mutableStateOf(initial.voiceProviderName) }
    var voiceEndpoint by remember(initial) { mutableStateOf(initial.voiceEndpoint) }
    var musicProvider by remember(initial) { mutableStateOf(initial.musicProviderName) }
    var musicEndpoint by remember(initial) { mutableStateOf(initial.musicEndpoint) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoirSurface,
        title = { Text("Proveedores API Audiovisuales", color = VipGold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Registra endpoints Cloud/webhook seguros. Nunca guardes claves API en la aplicación cliente; la app no simula vídeos falsos sin archivo real.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
                OutlinedTextField(value = imageProvider, onValueChange = { imageProvider = it }, label = { Text("Proveedor Imágenes") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = imageEndpoint, onValueChange = { imageEndpoint = it }, label = { Text("Webhook / Endpoint Imágenes HTTPS") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoProvider, onValueChange = { videoProvider = it }, label = { Text("Proveedor Vídeo 9:16") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoEndpoint, onValueChange = { videoEndpoint = it }, label = { Text("Webhook / Endpoint Vídeo HTTPS") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = voiceProvider, onValueChange = { voiceProvider = it }, label = { Text("Proveedor Voces / Doblaje") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = voiceEndpoint, onValueChange = { voiceEndpoint = it }, label = { Text("Webhook / Endpoint Voces HTTPS") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = musicProvider, onValueChange = { musicProvider = it }, label = { Text("Proveedor Música / SFX") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = musicEndpoint, onValueChange = { musicEndpoint = it }, label = { Text("Webhook / Endpoint Música HTTPS") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            imageProviderName = imageProvider.trim(),
                            imageEndpoint = imageEndpoint.trim(),
                            videoProviderName = videoProvider.trim(),
                            videoEndpoint = videoEndpoint.trim(),
                            voiceProviderName = voiceProvider.trim(),
                            voiceEndpoint = voiceEndpoint.trim(),
                            musicProviderName = musicProvider.trim(),
                            musicEndpoint = musicEndpoint.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
            ) {
                Text("Guardar proveedores")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = SilverMuted) } }
    )
}

@Composable
private fun StudioGenerateNextEpisodeDialog(
    suggestedEpisodeNumber: Int,
    existingEpisodes: List<StudioEpisodeDraft>,
    onDismiss: () -> Unit,
    onGenerate: (Int, String, Boolean) -> Unit
) {
    var epNumberText by remember { mutableStateOf(suggestedEpisodeNumber.toString()) }
    var notes by remember { mutableStateOf("") }
    var allowOverride by remember { mutableStateOf(false) }

    val parsedNum = (epNumberText.toIntOrNull() ?: suggestedEpisodeNumber).coerceAtLeast(1)
    val targetExisting = existingEpisodes.firstOrNull { it.episodeNumber == parsedNum.toLong() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoirSurface,
        title = { Text("Generar Episodio con Biblia IA", color = CrispWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = epNumberText,
                    onValueChange = { epNumberText = it.filter(Char::isDigit) },
                    label = { Text("Número de episodio") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Indicaciones de dirección (giros, tono, escena clave)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (targetExisting?.scriptApproved == true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allowOverride, onCheckedChange = { allowOverride = it })
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Ep. $parsedNum aprobado: autorizar sobreescritura explícita",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(parsedNum, notes.trim(), allowOverride) },
                enabled = targetExisting?.scriptApproved != true || allowOverride,
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
            ) {
                Text("Escribir guion")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = SilverMuted) } }
    )
}

@Composable
private fun StudioProjectPosterDialog(
    project: StudioProject,
    onDismiss: () -> Unit,
    onSave: (StudioProject) -> Unit
) {
    var posterUrl by remember(project.projectId, project.posterUrl) { mutableStateOf(project.posterUrl) }
    var featuredRankText by remember(project.projectId, project.featuredRank) { mutableStateOf(project.featuredRank.toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoirSurface,
        title = { Text("Portada 9:16 y Prioridad en Catálogo", color = VipGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Asigna una portada vertical HTTPS (9:16) desde tu CDN para que sustituya el póster base al publicar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
                OutlinedTextField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it; validationError = null },
                    label = { Text("URL portada HTTPS (.jpg / .png / .webp)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = featuredRankText,
                    onValueChange = { featuredRankText = it.filter(Char::isDigit) },
                    label = { Text("Posición destacada (1 = Hero principal)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(validationError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = posterUrl.trim()
                    if (trimmed.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(trimmed)) {
                        validationError = "Introduce una URL https:// válida o déjalo vacío."
                    } else {
                        onSave(
                            project.copy(
                                posterUrl = trimmed,
                                featuredRank = (featuredRankText.toLongOrNull() ?: project.featuredRank).coerceIn(0L, 10000L)
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
            ) {
                Text("Guardar portada")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = SilverMuted) } }
    )
}

@Composable
private fun StudioProductionPlaybookDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoirSurface,
        title = { Text("Producción Real 9:16 y Prueba Interna", color = VipGold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "1. Guion + Prompts en AI Series Studio:\nCrea la serie y genera cada episodio respetando la Biblia. Cada escena ya incluye tipo de plano, movimiento de cámara, diálogo, prompt visual 9:16 y prompt de voz/música.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CrispWhite
                )
                Text(
                    "2. Producir los clips reales (MP4 vertical 1080x1920):\n• Opción directa (API): configura tus webhooks en «APIs Media», define STUDIO_MEDIA_API_KEY en el servidor de Cloud Functions y pulsa «Enviar escena 9:16 a proveedor API externo» en el Editor de Guion.\n• Opción manual / estudio: pulsa «Pack JSON» para exportar el desglose completo e introducir cada escena en Runway, Kling, Luma, ElevenLabs o grabaciones reales, montando el MP4 final (60-120s, H.264 AAC 9:16).",
                    style = MaterialTheme.typography.bodySmall,
                    color = CrispWhite
                )
                Text(
                    "3. Alojar en CDN y vincular en Studio:\nSube el archivo .mp4 o HLS .m3u8 a Cloudflare R2 / Bunny / Firebase Hosting / CDN HTTPS, pega la URL en «Vídeo / Estreno» (o selecciona vídeo local para prueba previa en dispositivo), revisa en «Previsualizar» y pulsa «Publicar».",
                    style = MaterialTheme.typography.bodySmall,
                    color = CrispWhite
                )
                Text(
                    "4. Checklist Google Play Prueba Interna:\n• Despliega Cloud Functions (verifyGooglePlayPurchase, playRtdnWebhook, stripeWebhook, dispatchStudioMediaJob).\n• Sube el AAB firmado a Play Console -> Prueba interna y añade correos testers.\n• Crea los productos Play Billing (chispa_vip_monthly, chispa_vip_annual, chispa_episode_unlock, chispa_coins_100/500/1200) y prueba compras con licencia de tester sin coste real.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
            ) {
                Text("Entendido")
            }
        }
    )
}
