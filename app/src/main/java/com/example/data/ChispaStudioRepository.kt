package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminActivityLog
import com.example.model.Episode
import com.example.model.ScriptVersionRecord
import com.example.model.Series
import com.example.model.SeriesBible
import com.example.model.StudioEpisodeDraft
import com.example.model.StudioProject
import com.example.model.StudioSerialization
import com.example.model.StudioWorkflowStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChispaStudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminUser(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Debes iniciar sesión como propietario verificado.")
        return user.uid to (user.email ?: "")
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { UUID.randomUUID().toString().replace("-", "_") }
    }

    fun observeStudioProjects(): Flow<List<StudioProject>> = flow {
        requireAdminUser()
        val path = "studio_projects"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudioProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeStudioEpisodes(projectId: String): Flow<List<StudioEpisodeDraft>> = flow {
        requireAdminUser()
        val cleanPid = sanitizeId(projectId)
        val path = "studio_projects/$cleanPid/episodes"
        emitAll(
            db.collection("studio_projects").document(cleanPid).collection("episodes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudioEpisodeDraft::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.episodeNumber }
                }
                .catch { error ->
                    handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun fetchStudioEpisodesOnce(projectId: String): Result<List<StudioEpisodeDraft>> {
        val cleanPid = sanitizeId(projectId)
        val path = "studio_projects/$cleanPid/episodes"
        return try {
            requireAdminUser()
            val snap = db.collection("studio_projects").document(cleanPid).collection("episodes").get().await()
            val list = snap.toObjects(StudioEpisodeDraft::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.episodeNumber }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudioProject(project: StudioProject): Result<StudioProject> {
        val (uid, _) = try {
            requireAdminUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanPid = sanitizeId(project.projectId.ifBlank { project.id.ifBlank { "studio_${System.currentTimeMillis()}" } })
        val path = "studio_projects/$cleanPid"
        return try {
            val docRef = db.collection("studio_projects").document(cleanPid)
            val existing = docRef.get().await()
            val linkedSeriesId = project.linkedSeriesId.ifBlank { "series_$cleanPid" }.take(128)
            val safeTitle = project.title.take(140).ifBlank { project.provisionalTitle.take(140).ifBlank { "Serie sin título" } }
            val safeGenre = project.genre.take(60).ifBlank { "Drama" }

            val cleanPosterUrl = project.posterUrl.trim().take(1000)
            val safeFeaturedRank = project.featuredRank.coerceIn(0L, 10000L)

            if (!existing.exists()) {
                val payload = mapOf(
                    "projectId" to cleanPid,
                    "linkedSeriesId" to linkedSeriesId,
                    "posterUrl" to cleanPosterUrl,
                    "featuredRank" to safeFeaturedRank,
                    "title" to safeTitle,
                    "provisionalTitle" to project.provisionalTitle.take(140),
                    "genre" to safeGenre,
                    "targetAudience" to project.targetAudience.take(200),
                    "countryMarket" to project.countryMarket.take(120),
                    "language" to project.language.take(60).ifBlank { "Español" },
                    "plannedEpisodes" to project.plannedEpisodes.coerceIn(1L, 500L),
                    "episodeDurationSeconds" to project.episodeDurationSeconds.coerceIn(15L, 3600L),
                    "visualStyle" to project.visualStyle.take(200),
                    "storyType" to project.storyType.take(200),
                    "dramaticIntensity" to project.dramaticIntensity.take(80),
                    "desiredEnding" to project.desiredEnding.take(600),
                    "mainIdea" to project.mainIdea.take(2000),
                    "concept" to project.concept.take(4000),
                    "synopsis" to project.synopsis.take(4000),
                    "narrativeHook" to project.narrativeHook.take(2000),
                    "mainConflict" to project.mainConflict.take(2000),
                    "seasonArcJson" to project.seasonArcJson.take(24000).ifBlank { "[]" },
                    "seriesBibleJson" to project.seriesBibleJson.take(64000).ifBlank { "{}" },
                    "externalProvidersJson" to project.externalProvidersJson.take(12000).ifBlank { "{}" },
                    "workflowStatus" to StudioWorkflowStatus.fromValue(project.workflowStatus).firestoreValue,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "linkedSeriesId" to linkedSeriesId,
                    "posterUrl" to cleanPosterUrl,
                    "featuredRank" to safeFeaturedRank,
                    "title" to safeTitle,
                    "provisionalTitle" to project.provisionalTitle.take(140),
                    "genre" to safeGenre,
                    "targetAudience" to project.targetAudience.take(200),
                    "countryMarket" to project.countryMarket.take(120),
                    "language" to project.language.take(60).ifBlank { "Español" },
                    "plannedEpisodes" to project.plannedEpisodes.coerceIn(1L, 500L),
                    "episodeDurationSeconds" to project.episodeDurationSeconds.coerceIn(15L, 3600L),
                    "visualStyle" to project.visualStyle.take(200),
                    "storyType" to project.storyType.take(200),
                    "dramaticIntensity" to project.dramaticIntensity.take(80),
                    "desiredEnding" to project.desiredEnding.take(600),
                    "mainIdea" to project.mainIdea.take(2000),
                    "concept" to project.concept.take(4000),
                    "synopsis" to project.synopsis.take(4000),
                    "narrativeHook" to project.narrativeHook.take(2000),
                    "mainConflict" to project.mainConflict.take(2000),
                    "seasonArcJson" to project.seasonArcJson.take(24000).ifBlank { "[]" },
                    "seriesBibleJson" to project.seriesBibleJson.take(64000).ifBlank { "{}" },
                    "externalProvidersJson" to project.externalProvidersJson.take(12000).ifBlank { "{}" },
                    "workflowStatus" to StudioWorkflowStatus.fromValue(project.workflowStatus).firestoreValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(
                project.copy(
                    id = cleanPid,
                    projectId = cleanPid,
                    linkedSeriesId = linkedSeriesId,
                    title = safeTitle,
                    genre = safeGenre,
                    createdByUid = project.createdByUid.ifBlank { uid }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudioEpisode(
        episode: StudioEpisodeDraft,
        versionLabel: String? = null,
        versionNote: String? = null
    ): Result<StudioEpisodeDraft> {
        val (uid, _) = try {
            requireAdminUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanPid = sanitizeId(episode.projectId)
        val cleanEpId = sanitizeId(episode.id.ifBlank { "ep_${episode.episodeNumber}" })
        val path = "studio_projects/$cleanPid/episodes/$cleanEpId"
        return try {
            val epRef = db.collection("studio_projects").document(cleanPid).collection("episodes").document(cleanEpId)
            val existing = epRef.get().await()
            val safeTitle = episode.title.take(160).ifBlank { "Episodio ${episode.episodeNumber}" }
            val safeStatus = StudioWorkflowStatus.fromValue(episode.workflowStatus).firestoreValue

            if (!existing.exists()) {
                epRef.set(
                    mapOf(
                        "projectId" to cleanPid,
                        "episodeNumber" to episode.episodeNumber.coerceIn(1L, 500L),
                        "title" to safeTitle,
                        "openingHook" to episode.openingHook.take(1000),
                        "cliffhanger" to episode.cliffhanger.take(1000),
                        "synopsis" to episode.synopsis.take(1500),
                        "durationSeconds" to episode.durationSeconds.coerceIn(1L, 3600L),
                        "premium" to episode.premium,
                        "coinCost" to episode.coinCost.coerceIn(0L, 5000L),
                        "workflowStatus" to safeStatus,
                        "scriptApproved" to episode.scriptApproved,
                        "videoUrl" to episode.videoUrl.trim().take(1000),
                        "subtitlesJson" to episode.subtitlesJson.take(32000).ifBlank { "[]" },
                        "scheduledAt" to episode.scheduledAt.trim().take(40),
                        "scenesJson" to episode.scenesJson.take(64000).ifBlank { "[]" },
                        "updatedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                epRef.update(
                    mapOf(
                        "episodeNumber" to episode.episodeNumber.coerceIn(1L, 500L),
                        "title" to safeTitle,
                        "openingHook" to episode.openingHook.take(1000),
                        "cliffhanger" to episode.cliffhanger.take(1000),
                        "synopsis" to episode.synopsis.take(1500),
                        "durationSeconds" to episode.durationSeconds.coerceIn(1L, 3600L),
                        "premium" to episode.premium,
                        "coinCost" to episode.coinCost.coerceIn(0L, 5000L),
                        "workflowStatus" to safeStatus,
                        "scriptApproved" to episode.scriptApproved,
                        "videoUrl" to episode.videoUrl.trim().take(1000),
                        "subtitlesJson" to episode.subtitlesJson.take(32000).ifBlank { "[]" },
                        "scheduledAt" to episode.scheduledAt.trim().take(40),
                        "scenesJson" to episode.scenesJson.take(64000).ifBlank { "[]" },
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val saved = episode.copy(
                id = cleanEpId,
                projectId = cleanPid,
                title = safeTitle,
                workflowStatus = safeStatus,
                updatedByUid = uid
            )

            if (!versionLabel.isNullOrBlank()) {
                saveScriptVersionSnapshot(saved, versionLabel, versionNote.orEmpty()).getOrNull()
            }

            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveScriptVersionSnapshot(
        episode: StudioEpisodeDraft,
        versionLabel: String,
        note: String
    ): Result<Unit> {
        val (uid, _) = try {
            requireAdminUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanPid = sanitizeId(episode.projectId)
        val cleanEpId = sanitizeId(episode.id.ifBlank { "ep_${episode.episodeNumber}" })
        val versionId = "ver_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val path = "studio_projects/$cleanPid/episodes/$cleanEpId/script_versions/$versionId"
        return try {
            val snapshotPayload = org.json.JSONObject().apply {
                put("title", episode.title)
                put("openingHook", episode.openingHook)
                put("cliffhanger", episode.cliffhanger)
                put("synopsis", episode.synopsis)
                put("durationSeconds", episode.durationSeconds)
                put("scenesJson", episode.scenesJson)
            }.toString().take(64000)

            db.collection("studio_projects").document(cleanPid)
                .collection("episodes").document(cleanEpId)
                .collection("script_versions").document(versionId)
                .set(
                    mapOf(
                        "projectId" to cleanPid,
                        "episodeNumber" to episode.episodeNumber.coerceIn(1L, 500L),
                        "versionLabel" to versionLabel.take(60).ifBlank { "v1" },
                        "editorUid" to uid,
                        "note" to note.take(300),
                        "snapshotJson" to snapshotPayload,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchScriptVersions(projectId: String, episodeDocId: String): Result<List<ScriptVersionRecord>> {
        val cleanPid = sanitizeId(projectId)
        val cleanEpId = sanitizeId(episodeDocId)
        val path = "studio_projects/$cleanPid/episodes/$cleanEpId/script_versions"
        return try {
            requireAdminUser()
            val snap = db.collection("studio_projects").document(cleanPid)
                .collection("episodes").document(cleanEpId)
                .collection("script_versions")
                .get().await()
            val list = snap.toObjects(ScriptVersionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun appendBibleEvent(project: StudioProject, eventText: String, threadText: String, episodeSummary: String): Result<StudioProject> {
        val currentBible = StudioSerialization.decodeBible(project.seriesBibleJson)
        val updatedBible: SeriesBible = currentBible.copy(
            keyEvents = if (eventText.isBlank()) currentBible.keyEvents else (currentBible.keyEvents + eventText).distinct().takeLast(30),
            pendingPlotThreads = if (threadText.isBlank()) currentBible.pendingPlotThreads else (currentBible.pendingPlotThreads + threadText).distinct().takeLast(20),
            priorEpisodesSummary = if (episodeSummary.isBlank()) currentBible.priorEpisodesSummary else (currentBible.priorEpisodesSummary + episodeSummary).distinct().takeLast(50)
        )
        return saveStudioProject(project.copy(seriesBibleJson = StudioSerialization.encodeBible(updatedBible)))
    }

    suspend fun publishStudioEpisodeToCatalog(
        catalogRepo: ChispaRepository,
        project: StudioProject,
        episodeDraft: StudioEpisodeDraft,
        allProjectEpisodes: List<StudioEpisodeDraft>,
        publish: Boolean
    ): Result<String> {
        return try {
            requireAdminUser()
            val seriesId = sanitizeId(project.linkedSeriesId.ifBlank { "series_${project.projectId}" })
            val bible = StudioSerialization.decodeBible(project.seriesBibleJson)
            val castSummary = bible.characters.take(5).joinToString(" · ") { it.name }.take(600)

            val mergedEpisodes = allProjectEpisodes.filterNot { it.id == episodeDraft.id } + episodeDraft
            val publishedEpsCount = mergedEpisodes.count {
                if (it.id == episodeDraft.id) publish else it.workflowStatus == StudioWorkflowStatus.PUBLISHED.firestoreValue
            }.toLong().coerceAtLeast(if (publish) 1L else 0L)

            val freeCount = mergedEpisodes.count { !it.premium }.toLong().coerceAtLeast(0L)
            val existingSeriesSnap = db.collection("series").document(seriesId).get().await()
            val preservedPopularity = if (existingSeriesSnap.exists()) {
                existingSeriesSnap.getLong("popularityScore") ?: 100L
            } else {
                100L
            }
            val preservedSeriesLikes = if (existingSeriesSnap.exists()) {
                (existingSeriesSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
            } else {
                0L
            }

            val validPoster = project.posterUrl.trim().takeIf { com.example.model.ChispaCdnValidator.isValidHttpsUrl(it) }
            val seriesToSave = Series(
                id = seriesId,
                title = project.title.ifBlank { project.provisionalTitle },
                description = project.synopsis.ifBlank { project.concept }.ifBlank { "Serie original de CHISPA" },
                posterUrl = validPoster,
                posterKey = "img_poster_cenizas",
                category = project.genre.ifBlank { "Drama" },
                castSummary = castSummary,
                freeEpisodesCount = freeCount,
                tags = listOf(project.genre.ifBlank { "Drama" }),
                status = if (publishedEpsCount > 0L) "published" else "coming_soon",
                visibility = "public",
                episodeCount = publishedEpsCount,
                popularityScore = preservedPopularity,
                likesCount = preservedSeriesLikes,
                featuredRank = project.featuredRank.coerceIn(0L, 10000L)
            )
            catalogRepo.saveSeriesAsAdmin(seriesToSave, isNew = !existingSeriesSnap.exists()).getOrThrow()

            val scenes = StudioSerialization.decodeScenes(episodeDraft.scenesJson)
            val cuesJson = if (episodeDraft.subtitlesJson.isNotBlank() && episodeDraft.subtitlesJson != "[]") {
                episodeDraft.subtitlesJson
            } else {
                StudioSerialization.encodeSubtitlesJson(StudioSerialization.buildSubtitleCuesFromScenes(scenes))
            }

            val catalogEpId = sanitizeId("${seriesId}_ep_${episodeDraft.episodeNumber}")
            val existingEpSnap = db.collection("episodes").document(catalogEpId).get().await()
            val preservedEpLikes = if (existingEpSnap.exists()) {
                (existingEpSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
            } else {
                0L
            }
            val hasRealVideo = episodeDraft.videoUrl.trim().isNotBlank()
            val catalogEpStatus = when {
                !publish -> "draft"
                hasRealVideo -> "published"
                else -> "pending_video"
            }

            val catalogEpisode = Episode(
                id = catalogEpId,
                seriesId = seriesId,
                episodeNumber = episodeDraft.episodeNumber,
                title = episodeDraft.title,
                description = episodeDraft.synopsis.ifBlank { episodeDraft.openingHook },
                videoUrl = episodeDraft.videoUrl.trim(),
                durationSeconds = episodeDraft.durationSeconds,
                premium = episodeDraft.premium,
                coinCost = episodeDraft.coinCost,
                status = catalogEpStatus,
                visibility = if (publish) "public" else "hidden",
                scheduledAt = episodeDraft.scheduledAt,
                subtitlesJson = cuesJson,
                likesCount = preservedEpLikes
            )
            catalogRepo.saveEpisodeAsAdmin(catalogEpisode, isNew = !existingEpSnap.exists()).getOrThrow()

            val nextWorkflow = if (publish) StudioWorkflowStatus.PUBLISHED.firestoreValue else StudioWorkflowStatus.PENDING_APPROVAL.firestoreValue
            saveStudioEpisode(
                episodeDraft.copy(
                    workflowStatus = nextWorkflow,
                    subtitlesJson = cuesJson
                ),
                versionLabel = if (publish) "Publicado" else "Despublicado",
                versionNote = if (publish) "Publicado en el catálogo ($catalogEpStatus)" else "Retirado del catálogo público"
            ).getOrThrow()

            val projectStatus = if (publishedEpsCount > 0L) StudioWorkflowStatus.PUBLISHED.firestoreValue else StudioWorkflowStatus.IN_PRODUCTION.firestoreValue
            saveStudioProject(project.copy(linkedSeriesId = seriesId, workflowStatus = projectStatus)).getOrThrow()

            logAdminActivity(
                action = if (publish) "publish_episode" else "unpublish_episode",
                targetType = "episode",
                targetId = catalogEpId,
                summary = "${if (publish) "Publicado" else "Despublicado"} ${project.title} Ep.${episodeDraft.episodeNumber}"
            )

            Result.success(catalogEpId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "episodes")
            Result.failure(e)
        }
    }

    suspend fun logAdminActivity(
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        val (uid, email) = runCatching { requireAdminUser() }.getOrNull() ?: return
        val logId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        runCatching {
            val payload = mapOf(
                "actorUid" to uid,
                "actorEmail" to email.take(150),
                "action" to action.take(80).ifBlank { "admin_action" },
                "targetType" to targetType.take(60).ifBlank { "system" },
                "targetId" to sanitizeId(targetId),
                "summary" to summary.take(500).ifBlank { action },
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("admin_activity_logs").document(logId).set(payload).await()
        }.onFailure { err ->
            if (err is CancellationException) throw err
            handleFirestoreError(err, OperationType.CREATE, "admin_activity_logs/$logId")
        }
    }

    suspend fun fetchAdminActivityLogs(): Result<List<AdminActivityLog>> {
        val path = "admin_activity_logs"
        return try {
            requireAdminUser()
            val snap = db.collection(path).get().await()
            val logs = snap.toObjects(AdminActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
                .take(100)
            Result.success(logs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }
}
