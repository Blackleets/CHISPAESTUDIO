package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class StudioWorkflowStatus(val firestoreValue: String, val displayLabel: String) {
    DRAFT("draft", "BORRADOR"),
    IN_PRODUCTION("in_production", "EN PRODUCCIÓN"),
    PENDING_APPROVAL("pending_approval", "PENDIENTE DE APROBACIÓN"),
    PUBLISHED("published", "PUBLICADO");

    companion object {
        fun fromValue(raw: String): StudioWorkflowStatus =
            entries.firstOrNull { it.firestoreValue == raw } ?: DRAFT
    }
}

@Serializable
data class StudioBrief(
    val provisionalTitle: String = "",
    val genre: String = "Drama",
    val targetAudience: String = "Adultos 18-45 amantes de microdramas",
    val countryMarket: String = "España y Latinoamérica",
    val language: String = "Español",
    val plannedEpisodes: Int = 10,
    val episodeDurationSeconds: Int = 90,
    val visualStyle: String = "Cine noir vertical 9:16, alto contraste, luces neón y lujo oscuro",
    val storyType: String = "Serial adictivo con cliffhangers en cada episodio",
    val mainCharacters: String = "",
    val dramaticIntensity: String = "Alta · Giros en cada minuto",
    val desiredEnding: String = "Justicia poética tras gran revelación final",
    val mainIdea: String = "",
    val simpleIdeaMode: Boolean = false
)

@Serializable
data class CharacterSheet(
    val name: String = "",
    val role: String = "",
    val appearance: String = "",
    val personality: String = "",
    val secret: String = "",
    val arc: String = "",
    val colorKey: String = "elena"
)

@Serializable
data class CharacterRelationship(
    val from: String = "",
    val to: String = "",
    val dynamic: String = "",
    val tension: String = ""
)

@Serializable
data class SeasonArcPhase(
    val phaseTitle: String = "",
    val episodeRange: String = "",
    val goal: String = "",
    val climaxTwist: String = ""
)

@Serializable
data class SeriesBible(
    val characters: List<CharacterSheet> = emptyList(),
    val relationships: List<CharacterRelationship> = emptyList(),
    val locations: List<String> = emptyList(),
    val chronology: List<String> = emptyList(),
    val keyEvents: List<String> = emptyList(),
    val secrets: List<String> = emptyList(),
    val priorEpisodesSummary: List<String> = emptyList(),
    val pendingPlotThreads: List<String> = emptyList(),
    val seasonStructure: List<SeasonArcPhase> = emptyList()
)

@Serializable
data class StudioDialogueLine(
    val speaker: String = "",
    val speakerColorKey: String = "narrator",
    val text: String = "",
    val emotion: String = ""
)

@Serializable
data class SceneMediaJobState(
    val mediaKind: String = "",
    val status: String = "idle", // "idle" | "queued" | "completed" | "failed"
    val jobId: String = "",
    val assetUrl: String = "",
    val estimatedCostUsd: Double = 0.0,
    val errorMessage: String = "",
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class StudioScene(
    val sceneNumber: Int = 1,
    val charactersPresent: List<String> = emptyList(),
    val location: String = "",
    val visualDescription: String = "",
    val dialogues: List<StudioDialogueLine> = emptyList(),
    val estimatedSeconds: Int = 20,
    val shotType: String = "Primer plano vertical 9:16",
    val cameraMovement: String = "Travelling lento hacia delante",
    val musicAndAmbiance: String = "Tensión de cuerdas minimalista y lluvia",
    val visualPrompt: String = "",
    val audioPrompt: String = "",
    val mediaJobs: List<SceneMediaJobState> = emptyList()
)

object StudioCostCatalog {
    const val IMAGE_USD = 0.04
    const val VIDEO_USD = 0.45
    const val VOICE_USD = 0.05
    const val MUSIC_USD = 0.06
    const val SCRIPT_AI_USD = 0.01

    fun estimateForMediaKind(kind: String): Double = when (kind.lowercase()) {
        "video" -> VIDEO_USD
        "image" -> IMAGE_USD
        "voice" -> VOICE_USD
        "music" -> MUSIC_USD
        else -> 0.0
    }

    fun calculateEpisodeCostUsd(scenes: List<StudioScene>): Double {
        val jobsTotal = scenes.sumOf { scene ->
            scene.mediaJobs
                .filter { it.status == "queued" || it.status == "completed" }
                .sumOf { job ->
                    if (job.estimatedCostUsd > 0.0) job.estimatedCostUsd else estimateForMediaKind(job.mediaKind)
                }
        }
        return SCRIPT_AI_USD + jobsTotal
    }
}


@Serializable
data class ExternalMediaProviderConfig(
    val imageProviderName: String = "Pendiente de conectar",
    val imageEndpoint: String = "",
    val videoProviderName: String = "Pendiente de conectar",
    val videoEndpoint: String = "",
    val voiceProviderName: String = "Pendiente de conectar",
    val voiceEndpoint: String = "",
    val musicProviderName: String = "Pendiente de conectar",
    val musicEndpoint: String = "",
    val notes: String = "Las claves API se configuran exclusivamente en Cloud Functions/Secrets, nunca en la app cliente."
)

@Keep
@IgnoreExtraProperties
data class StudioProject(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val linkedSeriesId: String = "",
    val posterUrl: String = "",
    val featuredRank: Long = 4L,
    val title: String = "",
    val provisionalTitle: String = "",
    val genre: String = "Drama",
    val targetAudience: String = "",
    val countryMarket: String = "",
    val language: String = "Español",
    val plannedEpisodes: Long = 10L,
    val episodeDurationSeconds: Long = 90L,
    val visualStyle: String = "",
    val storyType: String = "",
    val dramaticIntensity: String = "",
    val desiredEnding: String = "",
    val mainIdea: String = "",
    val concept: String = "",
    val synopsis: String = "",
    val narrativeHook: String = "",
    val mainConflict: String = "",
    val seasonArcJson: String = "[]",
    val seriesBibleJson: String = "{}",
    val externalProvidersJson: String = "{}",
    val workflowStatus: String = StudioWorkflowStatus.DRAFT.firestoreValue,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioEpisodeDraft(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val episodeNumber: Long = 1L,
    val title: String = "",
    val openingHook: String = "",
    val cliffhanger: String = "",
    val synopsis: String = "",
    val durationSeconds: Long = 90L,
    val premium: Boolean = false,
    val coinCost: Long = 20L,
    val workflowStatus: String = StudioWorkflowStatus.DRAFT.firestoreValue,
    val scriptApproved: Boolean = false,
    val videoUrl: String = "",
    val subtitlesJson: String = "[]",
    val scheduledAt: String = "",
    val scenesJson: String = "[]",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScriptVersionRecord(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val episodeNumber: Long = 1L,
    val versionLabel: String = "",
    val editorUid: String = "",
    val note: String = "",
    val snapshotJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminActivityLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object StudioSerialization {
    val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    fun decodeBible(raw: String): SeriesBible =
        runCatching {
            if (raw.isBlank() || raw == "{}") SeriesBible()
            else json.decodeFromString<SeriesBible>(raw)
        }.getOrDefault(SeriesBible())

    fun encodeBible(bible: SeriesBible): String = json.encodeToString(bible)

    fun decodeSeasonArc(raw: String): List<SeasonArcPhase> =
        runCatching {
            if (raw.isBlank() || raw == "[]") emptyList()
            else json.decodeFromString<List<SeasonArcPhase>>(raw)
        }.getOrDefault(emptyList())

    fun encodeSeasonArc(phases: List<SeasonArcPhase>): String = json.encodeToString(phases)

    fun decodeScenes(raw: String): List<StudioScene> =
        runCatching {
            if (raw.isBlank() || raw == "[]") emptyList()
            else json.decodeFromString<List<StudioScene>>(raw)
        }.getOrDefault(emptyList())

    fun encodeScenes(scenes: List<StudioScene>): String = json.encodeToString(scenes)

    fun decodeProviders(raw: String): ExternalMediaProviderConfig =
        runCatching {
            if (raw.isBlank() || raw == "{}") ExternalMediaProviderConfig()
            else json.decodeFromString<ExternalMediaProviderConfig>(raw)
        }.getOrDefault(ExternalMediaProviderConfig())

    fun encodeProviders(cfg: ExternalMediaProviderConfig): String = json.encodeToString(cfg)

    fun buildSubtitleCuesFromScenes(scenes: List<StudioScene>): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        var cursorSec = 0
        scenes.forEach { scene ->
            val label = "Escena ${scene.sceneNumber} · ${scene.location}".trim()
            if (scene.dialogues.isEmpty()) {
                val dur = scene.estimatedSeconds.coerceAtLeast(5)
                cues.add(
                    SubtitleCue(
                        startSecond = cursorSec,
                        endSecond = cursorSec + dur,
                        speaker = "Narrador",
                        speakerColorKey = "narrator",
                        sceneLabel = label,
                        text = scene.visualDescription.take(220)
                    )
                )
                cursorSec += dur
            } else {
                val perLine = (scene.estimatedSeconds / scene.dialogues.size.coerceAtLeast(1)).coerceIn(3, 18)
                scene.dialogues.forEach { line ->
                    cues.add(
                        SubtitleCue(
                            startSecond = cursorSec,
                            endSecond = cursorSec + perLine,
                            speaker = line.speaker.ifBlank { "Narrador" },
                            speakerColorKey = line.speakerColorKey.ifBlank { "elena" },
                            sceneLabel = label,
                            text = line.text
                        )
                    )
                    cursorSec += perLine
                }
            }
        }
        return cues
    }

    fun encodeSubtitlesJson(cues: List<SubtitleCue>): String = json.encodeToString(cues)

    fun exportEpisodeMarkdown(project: StudioProject, episode: StudioEpisodeDraft): String {
        val scenes = decodeScenes(episode.scenesJson)
        return buildString {
            appendLine("# ${project.title} — Episodio ${episode.episodeNumber}: ${episode.title}")
            appendLine("**Género:** ${project.genre} · **Duración objetivo:** ${episode.durationSeconds}s · **Estado:** ${StudioWorkflowStatus.fromValue(episode.workflowStatus).displayLabel}")
            appendLine()
            appendLine("## Gancho Inicial (0-5s)")
            appendLine(episode.openingHook)
            appendLine()
            appendLine("## Sinopsis")
            appendLine(episode.synopsis)
            appendLine()
            scenes.forEach { sc ->
                appendLine("### Escena ${sc.sceneNumber} — ${sc.location} (~${sc.estimatedSeconds}s)")
                appendLine("- **Personajes:** ${sc.charactersPresent.joinToString(", ")}")
                appendLine("- **Plano / Cámara:** ${sc.shotType} · ${sc.cameraMovement}")
                appendLine("- **Música y Ambiente:** ${sc.musicAndAmbiance}")
                appendLine("- **Acción visual:** ${sc.visualDescription}")
                if (sc.visualPrompt.isNotBlank()) {
                    appendLine("- **Prompt Imagen/Vídeo:** `${sc.visualPrompt}`")
                }
                sc.dialogues.forEach { d ->
                    val emo = if (d.emotion.isNotBlank()) " (${d.emotion})" else ""
                    appendLine("  - **${d.speaker}$emo:** \"${d.text}\"")
                }
                appendLine()
            }
            appendLine("## Cliffhanger Final")
            appendLine(episode.cliffhanger)
        }
    }

    @Serializable
    private data class ProductionCharacterExport(
        val name: String,
        val role: String,
        val appearance: String,
        val personality: String
    )

    @Serializable
    private data class ProductionDialogueExport(
        val speaker: String,
        val emotion: String,
        val text: String
    )

    @Serializable
    private data class ProductionSceneExport(
        val sceneNumber: Int,
        val location: String,
        val estimatedSeconds: Int,
        val shotType: String,
        val cameraMovement: String,
        val musicAndAmbiance: String,
        val visualDescription: String,
        val visualPrompt9x16: String,
        val audioVoicePrompt: String,
        val charactersPresent: List<String>,
        val dialogues: List<ProductionDialogueExport>
    )

    @Serializable
    private data class ProductionPackExport(
        val platform: String,
        val format: String,
        val projectId: String,
        val seriesTitle: String,
        val genre: String,
        val language: String,
        val visualStyle: String,
        val episodeNumber: Long,
        val episodeTitle: String,
        val targetDurationSeconds: Long,
        val openingHook: String,
        val cliffhanger: String,
        val characters: List<ProductionCharacterExport>,
        val scenes: List<ProductionSceneExport>
    )

    private val prettyExportJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun exportProductionPackJson(project: StudioProject, episode: StudioEpisodeDraft): String {
        val bible = decodeBible(project.seriesBibleJson)
        val scenes = decodeScenes(episode.scenesJson)
        val pack = ProductionPackExport(
            platform = "CHISPA",
            format = "vertical_microdrama_9_16",
            projectId = project.projectId,
            seriesTitle = project.title.ifBlank { project.provisionalTitle },
            genre = project.genre,
            language = project.language,
            visualStyle = project.visualStyle,
            episodeNumber = episode.episodeNumber,
            episodeTitle = episode.title,
            targetDurationSeconds = episode.durationSeconds,
            openingHook = episode.openingHook,
            cliffhanger = episode.cliffhanger,
            characters = bible.characters.map { ch ->
                ProductionCharacterExport(
                    name = ch.name,
                    role = ch.role,
                    appearance = ch.appearance,
                    personality = ch.personality
                )
            },
            scenes = scenes.map { sc ->
                ProductionSceneExport(
                    sceneNumber = sc.sceneNumber,
                    location = sc.location,
                    estimatedSeconds = sc.estimatedSeconds,
                    shotType = sc.shotType,
                    cameraMovement = sc.cameraMovement,
                    musicAndAmbiance = sc.musicAndAmbiance,
                    visualDescription = sc.visualDescription,
                    visualPrompt9x16 = sc.visualPrompt,
                    audioVoicePrompt = sc.audioPrompt,
                    charactersPresent = sc.charactersPresent,
                    dialogues = sc.dialogues.map { line ->
                        ProductionDialogueExport(
                            speaker = line.speaker,
                            emotion = line.emotion,
                            text = line.text
                        )
                    }
                )
            }
        )
        return prettyExportJson.encodeToString(pack)
    }
}
