package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.SceneMediaJobState
import com.example.model.ScriptVersionRecord
import com.example.model.StudioCostCatalog
import com.example.model.StudioDialogueLine
import com.example.model.StudioEpisodeDraft
import com.example.model.StudioProject
import com.example.model.StudioScene
import com.example.model.StudioSerialization
import java.util.Locale
import com.example.ui.components.ChispaStatusBadge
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptEditorDialog(
    project: StudioProject,
    episode: StudioEpisodeDraft,
    versions: List<ScriptVersionRecord>,
    isAiBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveManual: (StudioEpisodeDraft, String, Boolean) -> Unit,
    onApproveOrReject: (Boolean) -> Unit,
    onRegenerateScene: (Int, String, Boolean) -> Unit,
    onRewriteEpisode: (String, Boolean) -> Unit,
    onRestoreVersion: (ScriptVersionRecord) -> Unit,
    onExportScript: () -> Unit,
    onDispatchSceneMedia: (StudioScene, String) -> Unit = { _, _ -> }
) {
    var title by remember(episode.id, episode.title) { mutableStateOf(episode.title) }
    var openingHook by remember(episode.id, episode.openingHook) { mutableStateOf(episode.openingHook) }
    var synopsis by remember(episode.id, episode.synopsis) { mutableStateOf(episode.synopsis) }
    var cliffhanger by remember(episode.id, episode.cliffhanger) { mutableStateOf(episode.cliffhanger) }
    var scenes by remember(episode.id, episode.scenesJson) {
        mutableStateOf(StudioSerialization.decodeScenes(episode.scenesJson))
    }
    var aiInstruction by remember { mutableStateOf("") }
    var allowOverwriteApproved by remember(episode.id, episode.scriptApproved) { mutableStateOf(false) }
    var showVersionHistory by remember { mutableStateOf(false) }
    var regenTargetScene by remember { mutableStateOf<StudioScene?>(null) }

    val canModify = !episode.scriptApproved || allowOverwriteApproved
    val providerCfg = remember(project.externalProvidersJson) {
        StudioSerialization.decodeProviders(project.externalProvidersJson)
    }
    val episodeCostUsd = remember(scenes) {
        StudioCostCatalog.calculateEpisodeCostUsd(scenes)
    }

    val saveManualNow: () -> Unit = {
        val updatedSubs = StudioSerialization.encodeSubtitlesJson(
            StudioSerialization.buildSubtitleCuesFromScenes(scenes)
        )
        onSaveManual(
            episode.copy(
                title = title.trim(),
                openingHook = openingHook.trim(),
                synopsis = synopsis.trim(),
                cliffhanger = cliffhanger.trim(),
                scenesJson = StudioSerialization.encodeScenes(scenes),
                subtitlesJson = updatedSubs
            ),
            "Guardado manual desde Editor de Guion",
            allowOverwriteApproved
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = ObsidianBg,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Editor de Guion · Ep. ${episode.episodeNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(project.title, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showVersionHistory = true }) {
                            Icon(Icons.Filled.History, contentDescription = "Historial de versiones", tint = VipGold)
                        }
                        IconButton(onClick = onExportScript) {
                            Icon(Icons.Filled.Share, contentDescription = "Exportar guion", tint = CrispWhite)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NoirSurface,
                        titleContentColor = CrispWhite,
                        navigationIconContentColor = CrispWhite
                    )
                )
            },
            bottomBar = {
                androidx.compose.material3.Surface(
                    color = NoirSurface,
                    border = BorderStroke(1.dp, NoirBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = saveManualNow,
                            enabled = canModify && !isAiBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Guardar guion y escenas (nueva versión)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .testTag("script_editor_list")
            ) {
                if (isAiBusy) {
                    item {
                        LinearProgressIndicator(color = VipGold, modifier = Modifier.fillMaxWidth())
                    }
                }

                // Approval status & lock control
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (episode.scriptApproved) EmeraldSuccess.copy(alpha = 0.14f) else NoirSurfaceElevated
                        ),
                        border = BorderStroke(1.dp, if (episode.scriptApproved) EmeraldSuccess else NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = if (episode.scriptApproved) Icons.Filled.Lock else Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (episode.scriptApproved) EmeraldSuccess else SilverMuted
                                    )
                                    Text(
                                        text = if (episode.scriptApproved) "GUION APROBADO Y PROTEGIDO" else "EN REVISIÓN / BORRADOR",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrispWhite
                                    )
                                }
                            }
                            Box(modifier = Modifier.testTag("episode_studio_cost_badge")) {
                                ChispaStatusBadge(
                                    text = stringResource(
                                        R.string.studio_episode_cost_label,
                                        String.format(Locale.US, "%.2f", episodeCostUsd)
                                    ),
                                    containerColor = VipGoldDark,
                                    contentColor = VipGold
                                )
                            }
                            if (episode.scriptApproved) {
                                Text(
                                    "La IA y los cambios masivos no modificarán este guion sin tu autorización manual explícita.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverMuted
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = allowOverwriteApproved, onCheckedChange = { allowOverwriteApproved = it })
                                    Text("Desbloquear autorización manual temporal", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApproveOrReject(true) },
                                    enabled = !episode.scriptApproved,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = NoirSurface),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Aprobar guion", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onApproveOrReject(false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rechazar", color = CrimsonError)
                                }
                            }
                        }
                    }
                }

                // Core metadata fields
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurface),
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título del episodio") }, enabled = canModify, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = openingHook, onValueChange = { openingHook = it }, label = { Text("Gancho inicial (0-5s)") }, minLines = 2, enabled = canModify, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = synopsis, onValueChange = { synopsis = it }, label = { Text("Sinopsis") }, minLines = 2, enabled = canModify, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = cliffhanger, onValueChange = { cliffhanger = it }, label = { Text("Cliffhanger final") }, minLines = 2, enabled = canModify, modifier = Modifier.fillMaxWidth())

                            Button(
                                onClick = saveManualNow,
                                enabled = canModify && !isAiBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Guardar cambios manuales (nueva versión)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // AI Rewrite section
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                        border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Reescritura inteligente respetando la Biblia", style = MaterialTheme.typography.titleMedium, color = VipGold)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Añadir conflicto sorpresa",
                                    "Cliffhanger mucho más impactante",
                                    "Diálogos más intensos y breves",
                                    "Cambiar el personaje traidor"
                                ).forEach { preset ->
                                    OutlinedButton(onClick = { aiInstruction = preset }) {
                                        Text(preset, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = aiInstruction,
                                onValueChange = { aiInstruction = it },
                                label = { Text("Instrucción para reescribir este episodio") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onRewriteEpisode(aiInstruction.trim(), allowOverwriteApproved) },
                                enabled = canModify && aiInstruction.isNotBlank() && !isAiBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = NoirSurface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Reescribir guion completo con IA", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Scenes list
                item {
                    Text("Escenas y Desglose de Producción (${scenes.size})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                }

                items(scenes, key = { it.sceneNumber }) { sc ->
                    val idx = scenes.indexOfFirst { it.sceneNumber == sc.sceneNumber }
                    SceneEditorCard(
                        scene = sc,
                        enabled = canModify,
                        isAiBusy = isAiBusy,
                        hasVideoProvider = providerCfg.videoEndpoint.isNotBlank(),
                        hasImageProvider = providerCfg.imageEndpoint.isNotBlank(),
                        hasVoiceProvider = providerCfg.voiceEndpoint.isNotBlank(),
                        hasMusicProvider = providerCfg.musicEndpoint.isNotBlank(),
                        onUpdateScene = { updatedScene ->
                            if (idx >= 0) {
                                scenes = scenes.toMutableList().apply { set(idx, updatedScene) }
                            }
                        },
                        onRegenerateWithAi = { regenTargetScene = sc },
                        onDispatchMedia = { kind -> onDispatchSceneMedia(sc, kind) }
                    )
                }
            }
        }
    }

    if (showVersionHistory) {
        AlertDialog(
            onDismissRequest = { showVersionHistory = false },
            containerColor = NoirSurface,
            title = { Text("Versiones anteriores (${versions.size})", color = VipGold) },
            text = {
                if (versions.isEmpty()) {
                    Text("No hay versiones anteriores guardadas todavía.", color = SilverMuted)
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(versions, key = { it.id }) { ver ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                                border = BorderStroke(1.dp, NoirBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(ver.versionLabel, style = MaterialTheme.typography.labelLarge, color = VipGold)
                                    if (ver.note.isNotBlank()) {
                                        Text(ver.note, style = MaterialTheme.typography.bodySmall, color = CrispWhite)
                                    }
                                    OutlinedButton(onClick = {
                                        onRestoreVersion(ver)
                                        showVersionHistory = false
                                    }) {
                                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restaurar esta versión")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVersionHistory = false }) { Text("Cerrar", color = CrispWhite) }
            }
        )
    }

    val targetScene = regenTargetScene
    if (targetScene != null) {
        var sceneInstr by remember(targetScene) { mutableStateOf("Haz esta escena más cinematográfica y con un diálogo más cortante.") }
        AlertDialog(
            onDismissRequest = { regenTargetScene = null },
            containerColor = NoirSurface,
            title = { Text("Regenerar Escena ${targetScene.sceneNumber} con IA", color = CrispWhite) },
            text = {
                OutlinedTextField(
                    value = sceneInstr,
                    onValueChange = { sceneInstr = it },
                    label = { Text("Qué cambiar en la escena") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sNum = targetScene.sceneNumber
                        regenTargetScene = null
                        onRegenerateScene(sNum, sceneInstr.trim(), allowOverwriteApproved)
                    },
                    enabled = canModify,
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
                ) {
                    Text("Regenerar escena")
                }
            },
            dismissButton = {
                TextButton(onClick = { regenTargetScene = null }) { Text("Cancelar", color = SilverMuted) }
            }
        )
    }
}

@Composable
private fun SceneEditorCard(
    scene: StudioScene,
    enabled: Boolean,
    isAiBusy: Boolean,
    hasVideoProvider: Boolean,
    hasImageProvider: Boolean,
    hasVoiceProvider: Boolean,
    hasMusicProvider: Boolean,
    onUpdateScene: (StudioScene) -> Unit,
    onRegenerateWithAi: () -> Unit,
    onDispatchMedia: (String) -> Unit
) {
    var expandedEdit by remember(scene.sceneNumber) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurface),
        border = BorderStroke(1.dp, NoirBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scene_editor_card_${scene.sceneNumber}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Escena ${scene.sceneNumber} · ${scene.location}", style = MaterialTheme.typography.titleMedium, color = VipGold, modifier = Modifier.weight(1f))
                ChispaStatusBadge("${scene.estimatedSeconds}s", NoirSurfaceElevated, SilverMuted)
            }
            Text("Personajes: ${scene.charactersPresent.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = CrispWhite)
            Text("Cámara: ${scene.shotType} · ${scene.cameraMovement}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
            Text("Música/Ambiente: ${scene.musicAndAmbiance}", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Text(scene.visualDescription, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
            if (scene.visualPrompt.isNotBlank()) {
                Text("Prompt visual IA: ${scene.visualPrompt}", style = MaterialTheme.typography.labelSmall, color = VipGold)
            }
            if (scene.audioPrompt.isNotBlank()) {
                Text("Prompt voz/audio IA: ${scene.audioPrompt}", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            scene.dialogues.forEach { d ->
                val emotionNote = if (d.emotion.isNotBlank()) " (${d.emotion})" else ""
                Text("${d.speaker}$emotionNote: «${d.text}»", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { expandedEdit = !expandedEdit }, modifier = Modifier.weight(1f)) {
                    Text(if (expandedEdit) "Ocultar edición" else "Editar escena")
                }
                OutlinedButton(onClick = onRegenerateWithAi, enabled = enabled && !isAiBusy, modifier = Modifier.weight(1f)) {
                    Text("Regenerar IA", color = VipGold)
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("video", "Vídeo 9:16", hasVideoProvider),
                    Triple("image", "Imagen", hasImageProvider),
                    Triple("voice", "Voz", hasVoiceProvider),
                    Triple("music", "Música", hasMusicProvider)
                ).forEach { (kind, label, configured) ->
                    OutlinedButton(
                        onClick = { onDispatchMedia(kind) },
                        enabled = !isAiBusy
                    ) {
                        Text(
                            text = if (configured) "$label ✓" else label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (configured) EmeraldSuccess else SilverMuted
                        )
                    }
                }
            }

            if (scene.mediaJobs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    scene.mediaJobs.forEach { job: SceneMediaJobState ->
                        val isFailed = job.status == "failed"
                        val isCompleted = job.status == "completed"
                        val accentColor = when {
                            isFailed -> CrimsonError
                            isCompleted -> EmeraldSuccess
                            else -> VipGold
                        }
                        Surface(
                            color = NoirSurfaceElevated,
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scene_media_job_${scene.sceneNumber}_${job.mediaKind}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${job.mediaKind.uppercase()} · ${job.status}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val costToDisplay = if (isFailed) 0.0 else job.estimatedCostUsd
                                    Text(
                                        text = "$${String.format(Locale.US, "%.2f", costToDisplay)} USD",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VipGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                val refText = job.assetUrl.ifBlank { job.jobId }
                                if (refText.isNotBlank()) {
                                    Text(
                                        text = refText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isFailed) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = CrimsonError,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = job.errorMessage.ifBlank { "Error al generar recurso" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonError,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onDispatchMedia(job.mediaKind) },
                                        enabled = !isAiBusy,
                                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("scene_retry_media_${scene.sceneNumber}_${job.mediaKind}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = CrimsonError,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.studio_retry_media),
                                            color = CrispWhite
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (expandedEdit) {
                OutlinedTextField(
                    value = scene.location,
                    onValueChange = { onUpdateScene(scene.copy(location = it)) },
                    label = { Text("Localización") },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scene.visualDescription,
                    onValueChange = { onUpdateScene(scene.copy(visualDescription = it)) },
                    label = { Text("Acción visual") },
                    enabled = enabled,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scene.shotType,
                    onValueChange = { onUpdateScene(scene.copy(shotType = it)) },
                    label = { Text("Tipo de plano") },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scene.cameraMovement,
                    onValueChange = { onUpdateScene(scene.copy(cameraMovement = it)) },
                    label = { Text("Movimiento de cámara") },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scene.musicAndAmbiance,
                    onValueChange = { onUpdateScene(scene.copy(musicAndAmbiance = it)) },
                    label = { Text("Música y ambiente") },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scene.visualPrompt,
                    onValueChange = { onUpdateScene(scene.copy(visualPrompt = it)) },
                    label = { Text("Prompt visual 9:16 para vídeo/imagen") },
                    enabled = enabled,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scene.audioPrompt,
                    onValueChange = { onUpdateScene(scene.copy(audioPrompt = it)) },
                    label = { Text("Prompt voz / audio / SFX") },
                    enabled = enabled,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                val dialoguesBlock = scene.dialogues.joinToString("\n") { "${it.speaker}: ${it.text}" }
                OutlinedTextField(
                    value = dialoguesBlock,
                    onValueChange = { raw ->
                        val parsed = raw.lines().filter { it.isNotBlank() }.mapIndexed { lineIdx, line ->
                            val prev = scene.dialogues.getOrNull(lineIdx)
                            val idx = line.indexOf(':')
                            if (idx > 0) {
                                val parsedSpeaker = line.substring(0, idx).trim()
                                val preservedEmotion = if (prev != null && prev.speaker.equals(parsedSpeaker, ignoreCase = true)) {
                                    prev.emotion
                                } else {
                                    prev?.emotion ?: ""
                                }
                                StudioDialogueLine(
                                    speaker = parsedSpeaker,
                                    speakerColorKey = prev?.speakerColorKey?.takeIf {
                                        prev.speaker.equals(parsedSpeaker, ignoreCase = true)
                                    } ?: parsedSpeaker.lowercase(),
                                    text = line.substring(idx + 1).trim(),
                                    emotion = preservedEmotion
                                )
                            } else {
                                StudioDialogueLine(
                                    speaker = "Narrador",
                                    speakerColorKey = "narrator",
                                    text = line.trim(),
                                    emotion = prev?.emotion ?: ""
                                )
                            }
                        }
                        onUpdateScene(scene.copy(dialogues = parsed))
                    },
                    label = { Text("Diálogos (Personaje: texto)") },
                    enabled = enabled,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
