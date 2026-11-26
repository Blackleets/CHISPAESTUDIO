package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AnalyticsEvent
import com.example.model.AnalyticsSummary
import com.example.model.AnalyticsSummaryDoc
import com.example.model.ChispaCdnValidator
import com.example.model.ContentReport
import com.example.model.Episode
import com.example.model.Microdrama
import com.example.model.MonetizationConfig
import com.example.model.PaymentRecord
import com.example.model.Series
import com.example.model.Subscription
import com.example.model.UserLikeItem
import com.example.model.UserListItem
import com.example.model.UserProfile
import com.example.model.UserWallet
import com.example.model.WatchHistoryItem
import com.example.model.WatchProgress
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class PagedResult<T>(
    val items: List<T>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

class ChispaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val SERIES_STREAM_LIMIT = 100L
        const val EPISODES_STREAM_LIMIT = 300L
        const val MICRODRAMA_STREAM_LIMIT = 100L
        const val USER_COLLECTION_LIMIT = 150L
        const val WATCH_HISTORY_LIMIT = 100L
        const val DELETE_BATCH_LIMIT = 250L
    }

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("El usuario debe iniciar sesión con Google para sincronizar con Firestore.")
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { UUID.randomUUID().toString().replace("-", "_") }
    }

    suspend fun checkIsAdmin(user: FirebaseUser): Boolean {
        if (user.email == "leerenmos@gmail.com" && user.isEmailVerified) return true
        return try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            false
        }
    }

    suspend fun ensureUserProfileAndSync(
        user: FirebaseUser,
        localSnapshot: LocalChispaSnapshot,
        isAdmin: Boolean
    ): Result<Unit> {
        val uid = user.uid
        val userDocPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", user.displayName?.take(80)?.ifBlank { "Espectador CHISPA" } ?: "Espectador CHISPA")
                    user.email?.take(150)?.let { put("email", it) }
                    user.photoUrl?.toString()?.take(500)?.let { put("avatarUrl", it) }
                    put("role", "user")
                    put("gdprConsent", localSnapshot.gdprConsent)
                    put("analyticsOptIn", localSnapshot.analyticsOptIn)
                    put("notificationsOptIn", localSnapshot.notificationsEnabled)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.set(payload).await()
            }

            // Migrate local My List without destroying existing cloud entries
            localSnapshot.myListSeriesIds.forEach { seriesId ->
                val cleanSeriesId = sanitizeId(seriesId)
                val listRef = userRef.collection("user_list").document(cleanSeriesId)
                if (!listRef.get().await().exists()) {
                    listRef.set(
                        mapOf(
                            "userId" to uid,
                            "seriesId" to cleanSeriesId,
                            "addedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Migrate local Likes without destroying existing cloud entries
            localSnapshot.likedSeriesIds.forEach { seriesId ->
                val cleanSeriesId = sanitizeId(seriesId)
                val likeRef = userRef.collection("user_likes").document(cleanSeriesId)
                if (!likeRef.get().await().exists()) {
                    likeRef.set(
                        mapOf(
                            "userId" to uid,
                            "seriesId" to cleanSeriesId,
                            "likedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Migrate local watch progress keeping highest progress
            localSnapshot.watchProgress.values.forEach { localProg ->
                val cleanEpId = sanitizeId(localProg.episodeId)
                val cleanSeriesId = sanitizeId(localProg.seriesId)
                val progRef = userRef.collection("watch_progress").document(cleanEpId)
                val cloudSnap = progRef.get().await()
                if (!cloudSnap.exists()) {
                    progRef.set(
                        mapOf(
                            "userId" to uid,
                            "seriesId" to cleanSeriesId,
                            "episodeId" to cleanEpId,
                            "episodeNumber" to localProg.episodeNumber.coerceIn(1L, 500L),
                            "progressSeconds" to localProg.progressSeconds.coerceIn(0L, 3600L),
                            "durationSeconds" to localProg.durationSeconds.coerceIn(1L, 3600L),
                            "completed" to localProg.completed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val cloudSeconds = cloudSnap.getLong("progressSeconds") ?: 0L
                    val cloudCompleted = cloudSnap.getBoolean("completed") ?: false
                    if (localProg.progressSeconds > cloudSeconds || (localProg.completed && !cloudCompleted)) {
                        progRef.update(
                            mapOf(
                                "episodeNumber" to localProg.episodeNumber.coerceIn(1L, 500L),
                                "progressSeconds" to maxOf(localProg.progressSeconds, cloudSeconds).coerceIn(0L, 3600L),
                                "durationSeconds" to localProg.durationSeconds.coerceIn(1L, 3600L),
                                "completed" to (localProg.completed || cloudCompleted),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            // Migrate local watch history
            localSnapshot.watchHistory.take(25).forEach { hist ->
                val cleanEpId = sanitizeId(hist.episodeId)
                val cleanSeriesId = sanitizeId(hist.seriesId)
                val histRef = userRef.collection("watch_history").document(cleanEpId)
                if (!histRef.get().await().exists()) {
                    histRef.set(
                        mapOf(
                            "userId" to uid,
                            "seriesId" to cleanSeriesId,
                            "episodeId" to cleanEpId,
                            "episodeNumber" to hist.episodeNumber.coerceIn(1L, 500L),
                            "seriesTitle" to hist.seriesTitle.take(140).ifBlank { "Serie" },
                            "episodeTitle" to hist.episodeTitle.take(160).ifBlank { "Episodio" },
                            "watchedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Bootstrap catalog & config if signed-in user is admin and catalog is empty
            if (isAdmin) {
                seedCatalogIfEmptyAsAdmin().getOrNull()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
            Result.failure(e)
        }
    }

    suspend fun seedCatalogIfEmptyAsAdmin(): Result<Unit> {
        return try {
            val existingSeries = db.collection("series").limit(1).get().await()
            if (existingSeries.isEmpty) {
                ChispaCatalogSeed.defaultSeries.forEach { series ->
                    saveSeriesAsAdmin(series, isNew = true).getOrThrow()
                }
                ChispaCatalogSeed.defaultEpisodes.forEach { ep ->
                    saveEpisodeAsAdmin(ep, isNew = true).getOrThrow()
                }
            }
            val configRef = db.collection("app_config").document("monetization")
            if (!configRef.get().await().exists()) {
                saveMonetizationConfigAsAdmin(MonetizationConfig()).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "series")
            Result.failure(e)
        }
    }

    fun observePublicSeries(): Flow<List<Series>> = flow {
        requireUserId()
        val path = "series"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(SERIES_STREAM_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun fetchSeriesPage(
        lastVisible: DocumentSnapshot? = null,
        pageSize: Long = 25L
    ): Result<PagedResult<Series>> {
        val safePageSize = pageSize.coerceIn(1L, 100L)
        return try {
            requireUserId()
            var query: Query = db.collection("series")
                .whereEqualTo("visibility", "public")
                .orderBy("featuredRank", Query.Direction.ASCENDING)
                .limit(safePageSize)
            if (lastVisible != null) {
                query = query.startAfter(lastVisible)
            }
            val snap = query.get().await()
            val items = snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(
                PagedResult(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.size().toLong() >= safePageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "series")
            Result.failure(e)
        }
    }

    fun observePublicEpisodes(): Flow<List<Episode>> = flow {
        requireUserId()
        val path = "episodes"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(EPISODES_STREAM_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePublicMicrodramas(): Flow<List<Microdrama>> = flow {
        requireUserId()
        val path = "microdramas"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .limit(MICRODRAMA_STREAM_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(Microdrama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllSeriesAsAdmin(): Flow<List<Series>> = flow {
        requireUserId()
        val path = "series"
        emitAll(
            db.collection(path)
                .limit(SERIES_STREAM_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllEpisodesAsAdmin(): Flow<List<Episode>> = flow {
        requireUserId()
        val path = "episodes"
        emitAll(
            db.collection(path)
                .limit(EPISODES_STREAM_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeUserList(userId: String): Flow<List<UserListItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/user_list"
        emitAll(
            db.collection("users").document(uid).collection("user_list")
                .limit(USER_COLLECTION_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(UserListItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserLikes(userId: String): Flow<List<UserLikeItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/user_likes"
        emitAll(
            db.collection("users").document(uid).collection("user_likes")
                .limit(USER_COLLECTION_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(UserLikeItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserWallet(userId: String): Flow<UserWallet?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/wallet/main"
        emitAll(
            db.collection("users").document(uid).collection("wallet").document("main")
                .snapshots()
                .map { snap -> snap.toObject(UserWallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeWatchProgress(userId: String): Flow<List<WatchProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/watch_progress"
        emitAll(
            db.collection("users").document(uid).collection("watch_progress")
                .limit(USER_COLLECTION_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(WatchProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/watch_history"
        emitAll(
            db.collection("users").document(uid).collection("watch_history")
                .limit(WATCH_HISTORY_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(WatchHistoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserSubscriptions(userId: String): Flow<List<Subscription>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/subscriptions"
        emitAll(
            db.collection("users").document(uid).collection("subscriptions")
                .limit(20L)
                .snapshots()
                .map { snap -> snap.toObjects(Subscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserPayments(userId: String): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/payments"
        emitAll(
            db.collection("users").document(uid).collection("payments")
                .limit(USER_COLLECTION_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMonetizationConfig(): Flow<MonetizationConfig?> = flow {
        requireUserId()
        val path = "app_config/monetization"
        emitAll(
            db.collection("app_config").document("monetization")
                .snapshots()
                .map { snap -> snap.toObject(MonetizationConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun toggleUserList(userId: String, seriesId: String, add: Boolean): Result<Unit> {
        val cleanSeriesId = sanitizeId(seriesId)
        val path = "users/$userId/user_list/$cleanSeriesId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("user_list").document(cleanSeriesId)
            if (add) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "seriesId" to cleanSeriesId,
                        "addedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (add) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleUserLike(userId: String, seriesId: String, liked: Boolean): Result<Unit> {
        val cleanSeriesId = sanitizeId(seriesId)
        val path = "users/$userId/user_likes/$cleanSeriesId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val likeRef = db.collection("users").document(uid).collection("user_likes").document(cleanSeriesId)
            val seriesRef = db.collection("series").document(cleanSeriesId)
            db.runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val seriesSnap = tx.get(seriesRef)
                val alreadyLiked = likeSnap.exists()
                if (liked && !alreadyLiked) {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "seriesId" to cleanSeriesId,
                            "likedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (seriesSnap.exists()) {
                        val currentLikes = (seriesSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                        tx.update(
                            seriesRef,
                            mapOf(
                                "likesCount" to (currentLikes + 1L).coerceAtMost(100_000_000L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else if (!liked && alreadyLiked) {
                    tx.delete(likeRef)
                    if (seriesSnap.exists()) {
                        val currentLikes = (seriesSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                        if (currentLikes > 0L) {
                            tx.update(
                                seriesRef,
                                mapOf(
                                    "likesCount" to (currentLikes - 1L).coerceAtLeast(0L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (liked) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleEpisodeLike(userId: String, episodeId: String, liked: Boolean): Result<Long> {
        val cleanEpisodeId = sanitizeId(episodeId)
        val path = "users/$userId/episode_likes/$cleanEpisodeId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val likeRef = db.collection("users").document(uid).collection("episode_likes").document(cleanEpisodeId)
            val episodeRef = db.collection("episodes").document(cleanEpisodeId)
            val updatedCount = db.runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val episodeSnap = tx.get(episodeRef)
                val currentLikes = (episodeSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                val alreadyLiked = likeSnap.exists()
                if (liked && !alreadyLiked) {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "episodeId" to cleanEpisodeId,
                            "likedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (episodeSnap.exists()) {
                        val nextLikes = (currentLikes + 1L).coerceAtMost(100_000_000L)
                        tx.update(
                            episodeRef,
                            mapOf(
                                "likesCount" to nextLikes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        nextLikes
                    } else {
                        currentLikes + 1L
                    }
                } else if (!liked && alreadyLiked) {
                    tx.delete(likeRef)
                    if (episodeSnap.exists() && currentLikes > 0L) {
                        val nextLikes = (currentLikes - 1L).coerceAtLeast(0L)
                        tx.update(
                            episodeRef,
                            mapOf(
                                "likesCount" to nextLikes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        nextLikes
                    } else {
                        (currentLikes - 1L).coerceAtLeast(0L)
                    }
                } else {
                    currentLikes
                }
            }.await()
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (liked) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndUserData(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val userRef = db.collection("users").document(uid)
            val ownerSubcollections = listOf(
                "user_list",
                "user_likes",
                "episode_likes",
                "microdrama_likes",
                "favorite_microdramas",
                "my_list_microdramas",
                "watch_progress",
                "watch_history",
                "wallet",
                "devices"
            )
            ownerSubcollections.forEach { subName ->
                while (true) {
                    val page = userRef.collection(subName).limit(DELETE_BATCH_LIMIT).get().await()
                    if (page.isEmpty) break
                    val batch = db.batch()
                    page.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                    if (page.size().toLong() < DELETE_BATCH_LIMIT) break
                }
            }
            userRef.delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("Por seguridad de Google, vuelve a iniciar sesión e inténtalo inmediatamente para eliminar tu cuenta definitivamente.")
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun saveWatchProgress(
        userId: String,
        seriesId: String,
        episodeId: String,
        episodeNumber: Long,
        progressSeconds: Long,
        durationSeconds: Long,
        completed: Boolean
    ): Result<Unit> {
        val cleanSeriesId = sanitizeId(seriesId)
        val cleanEpId = sanitizeId(episodeId)
        val path = "users/$userId/watch_progress/$cleanEpId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("watch_progress").document(cleanEpId)
            val existing = docRef.get().await()
            val safeEpNum = episodeNumber.coerceIn(1L, 500L)
            val safeProg = progressSeconds.coerceIn(0L, 3600L)
            val safeDur = durationSeconds.coerceIn(1L, 3600L)
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "seriesId" to cleanSeriesId,
                        "episodeId" to cleanEpId,
                        "episodeNumber" to safeEpNum,
                        "progressSeconds" to safeProg,
                        "durationSeconds" to safeDur,
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val alreadyCompleted = existing.getBoolean("completed") ?: false
                docRef.update(
                    mapOf(
                        "episodeNumber" to safeEpNum,
                        "progressSeconds" to safeProg,
                        "durationSeconds" to safeDur,
                        "completed" to (completed || alreadyCompleted),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordWatchHistory(
        userId: String,
        seriesId: String,
        episodeId: String,
        episodeNumber: Long,
        seriesTitle: String,
        episodeTitle: String
    ): Result<Unit> {
        val cleanSeriesId = sanitizeId(seriesId)
        val cleanEpId = sanitizeId(episodeId)
        val path = "users/$userId/watch_history/$cleanEpId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("watch_history").document(cleanEpId)
            val existing = docRef.get().await()
            val safeEpNum = episodeNumber.coerceIn(1L, 500L)
            val safeSeriesTitle = seriesTitle.take(140).ifBlank { "Serie" }
            val safeEpTitle = episodeTitle.take(160).ifBlank { "Episodio" }
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "seriesId" to cleanSeriesId,
                        "episodeId" to cleanEpId,
                        "episodeNumber" to safeEpNum,
                        "seriesTitle" to safeSeriesTitle,
                        "episodeTitle" to safeEpTitle,
                        "watchedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "episodeNumber" to safeEpNum,
                        "seriesTitle" to safeSeriesTitle,
                        "episodeTitle" to safeEpTitle,
                        "watchedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConsentPreferences(
        userId: String,
        gdprConsent: Boolean,
        analyticsOptIn: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "gdprConsent" to gdprConsent,
                    "analyticsOptIn" to analyticsOptIn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationOptIn(
        userId: String,
        enabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "notificationsOptIn" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDeviceNotificationToken(
        userId: String,
        deviceId: String,
        fcmToken: String,
        locale: String,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        val cleanDeviceId = sanitizeId(deviceId)
        val cleanToken = fcmToken.trim().take(512)
        if (cleanToken.length < 10) {
            return Result.failure(IllegalArgumentException("Token FCM inválido."))
        }
        val cleanLocale = locale.trim().take(16).ifBlank { "es" }
        val path = "users/$userId/devices/$cleanDeviceId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("devices").document(cleanDeviceId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fcmToken" to cleanToken,
                        "platform" to "android",
                        "locale" to cleanLocale,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "locale" to cleanLocale,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createPendingPaymentIntent(
        userId: String,
        amountCents: Long,
        itemType: String,
        itemId: String,
        providerReferenceOverride: String? = null
    ): Result<Pair<String, String>> {
        val paymentId = "pay_${UUID.randomUUID().toString().replace("-", "_").take(20)}"
        val path = "users/$userId/payments/$paymentId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val providerRef = providerReferenceOverride
                ?.take(980)
                ?.ifBlank { null }
                ?: "pending_stripe_webhook_${UUID.randomUUID().toString().take(12)}"
            db.collection("users").document(uid).collection("payments").document(paymentId).set(
                mapOf(
                    "userId" to uid,
                    "amountCents" to amountCents.coerceIn(0L, 1000000L),
                    "currency" to "EUR",
                    "status" to "pending_verification",
                    "providerReference" to providerRef,
                    "itemType" to itemType,
                    "itemId" to sanitizeId(itemId),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (itemType == "subscription") {
                val subId = "sub_${sanitizeId(itemId)}"
                val subRef = db.collection("users").document(uid).collection("subscriptions").document(subId)
                if (!subRef.get().await().exists()) {
                    subRef.set(
                        mapOf(
                            "userId" to uid,
                            "plan" to if (itemId == "annual") "annual" else "monthly",
                            "status" to "pending_webhook",
                            "startDate" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(paymentId to providerRef)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun logAnalyticsEvent(
        userId: String,
        eventType: String,
        seriesId: String,
        episodeId: String,
        watchedSeconds: Long
    ): Result<Unit> {
        val eventId = "evt_${UUID.randomUUID().toString().replace("-", "_").take(24)}"
        val path = "analytics_events/$eventId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("analytics_events").document(eventId).set(
                mapOf(
                    "userId" to uid,
                    "eventType" to eventType,
                    "seriesId" to sanitizeId(seriesId),
                    "episodeId" to sanitizeId(episodeId),
                    "watchedSeconds" to watchedSeconds.coerceIn(0L, 3600L),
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

    // --- ADMIN OPERATIONS (Guarded by Firestore isAdmin() rules) ---

    suspend fun saveSeriesAsAdmin(series: Series, isNew: Boolean): Result<String> {
        val seriesId = sanitizeId(series.id.ifBlank { "series_${System.currentTimeMillis()}" })
        val path = "series/$seriesId"
        return try {
            requireUserId()
            val cleanPoster = series.posterUrl?.trim()?.ifBlank { null }
            if (cleanPoster != null && !ChispaCdnValidator.isValidHttpsUrl(cleanPoster)) {
                return Result.failure(IllegalArgumentException("La URL de portada debe usar HTTPS válido."))
            }
            val docRef = db.collection("series").document(seriesId)
            val exists = docRef.get().await().exists()
            if (isNew && !exists) {
                val payload = buildMap<String, Any> {
                    put("title", series.title.take(140).ifBlank { "Nueva serie" })
                    put("description", series.description.take(1500).ifBlank { "Sin sinopsis" })
                    cleanPoster?.take(1000)?.let { put("posterUrl", it) }
                    series.posterKey?.take(100)?.let { put("posterKey", it) }
                    put("category", series.category.take(60).ifBlank { "Drama" })
                    put("castSummary", series.castSummary.take(600))
                    put("freeEpisodesCount", series.freeEpisodesCount.coerceIn(0L, 500L))
                    put("tags", series.tags.take(20))
                    put("status", series.status)
                    put("visibility", series.visibility)
                    put("episodeCount", series.episodeCount.coerceIn(0L, 500L))
                    put("popularityScore", series.popularityScore.coerceIn(0L, 100000000L))
                    put("likesCount", series.likesCount.coerceIn(0L, 100000000L))
                    put("featuredRank", series.featuredRank.coerceIn(0L, 10000L))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to series.title.take(140).ifBlank { "Serie" },
                    "description" to series.description.take(1500).ifBlank { "Sin sinopsis" },
                    "category" to series.category.take(60).ifBlank { "Drama" },
                    "castSummary" to series.castSummary.take(600),
                    "freeEpisodesCount" to series.freeEpisodesCount.coerceIn(0L, 500L),
                    "tags" to series.tags.take(20),
                    "status" to series.status,
                    "visibility" to series.visibility,
                    "episodeCount" to series.episodeCount.coerceIn(0L, 500L),
                    "popularityScore" to series.popularityScore.coerceIn(0L, 100000000L),
                    "likesCount" to series.likesCount.coerceIn(0L, 100000000L),
                    "featuredRank" to series.featuredRank.coerceIn(0L, 10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                cleanPoster?.let { updates["posterUrl"] = it.take(1000) }
                series.posterKey?.let { updates["posterKey"] = it.take(100) }
                docRef.update(updates).await()
            }
            Result.success(seriesId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEpisodeAsAdmin(episode: Episode, isNew: Boolean): Result<String> {
        val epId = sanitizeId(episode.id.ifBlank { "${episode.seriesId}_ep_${episode.episodeNumber}_${System.currentTimeMillis()}" })
        val cleanSeriesId = sanitizeId(episode.seriesId)
        val path = "episodes/$epId"
        return try {
            requireUserId()
            val cleanVideoUrl = episode.videoUrl.trim()
            if (cleanVideoUrl.isNotBlank() &&
                !ChispaCdnValidator.isValidHttpsUrl(cleanVideoUrl) &&
                !cleanVideoUrl.startsWith("content://")
            ) {
                return Result.failure(IllegalArgumentException("La URL de vídeo CDN debe ser HTTPS (HLS .m3u8 o MP4)."))
            }
            if (!ChispaCdnValidator.isValidSubtitleJson(episode.subtitlesJson)) {
                return Result.failure(IllegalArgumentException("El JSON de subtítulos no tiene un formato válido."))
            }
            val docRef = db.collection("episodes").document(epId)
            val exists = docRef.get().await().exists()
            val computedStatus = if (cleanVideoUrl.isNotBlank() && episode.status == "pending_video") {
                "published"
            } else {
                episode.status.ifBlank { "pending_video" }
            }
            if (isNew && !exists) {
                docRef.set(
                    mapOf(
                        "seriesId" to cleanSeriesId,
                        "episodeNumber" to episode.episodeNumber.coerceIn(1L, 500L),
                        "title" to episode.title.take(160).ifBlank { "Episodio ${episode.episodeNumber}" },
                        "description" to episode.description.take(1500).ifBlank { "Sin descripción" },
                        "videoUrl" to cleanVideoUrl.take(1000),
                        "durationSeconds" to episode.durationSeconds.coerceIn(1L, 3600L),
                        "premium" to episode.premium,
                        "coinCost" to episode.coinCost.coerceIn(0L, 5000L),
                        "status" to computedStatus,
                        "visibility" to episode.visibility,
                        "scheduledAt" to episode.scheduledAt.trim().take(40),
                        "subtitlesJson" to episode.subtitlesJson.take(32000).ifBlank { "[]" },
                        "likesCount" to episode.likesCount.coerceIn(0L, 100000000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "seriesId" to cleanSeriesId,
                        "episodeNumber" to episode.episodeNumber.coerceIn(1L, 500L),
                        "title" to episode.title.take(160).ifBlank { "Episodio ${episode.episodeNumber}" },
                        "description" to episode.description.take(1500).ifBlank { "Sin descripción" },
                        "videoUrl" to cleanVideoUrl.take(1000),
                        "durationSeconds" to episode.durationSeconds.coerceIn(1L, 3600L),
                        "premium" to episode.premium,
                        "coinCost" to episode.coinCost.coerceIn(0L, 5000L),
                        "status" to computedStatus,
                        "visibility" to episode.visibility,
                        "scheduledAt" to episode.scheduledAt.trim().take(40),
                        "subtitlesJson" to episode.subtitlesJson.take(32000).ifBlank { "[]" },
                        "likesCount" to episode.likesCount.coerceIn(0L, 100000000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(epId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMicrodramaAsAdmin(microdrama: Microdrama, isNew: Boolean): Result<String> {
        val microdramaId = sanitizeId(microdrama.id.ifBlank { "microdrama_${System.currentTimeMillis()}" })
        val path = "microdramas/$microdramaId"
        return try {
            requireUserId()
            val cleanVideoUrl = microdrama.videoUrl.trim()
            if (!ChispaCdnValidator.isValidHttpsUrl(cleanVideoUrl)) {
                return Result.failure(IllegalArgumentException("La URL del vídeo del microdrama debe ser HTTPS válido."))
            }
            val cleanThumb = microdrama.thumbnailUrl?.trim()?.ifBlank { null }
            if (cleanThumb != null && !ChispaCdnValidator.isValidHttpsUrl(cleanThumb)) {
                return Result.failure(IllegalArgumentException("La URL de miniatura debe usar HTTPS válido."))
            }
            val cleanMicrodrama = microdrama.copy(
                id = microdramaId,
                videoUrl = cleanVideoUrl,
                thumbnailUrl = cleanThumb,
                seriesId = microdrama.seriesId?.trim()?.ifBlank { null }?.let(::sanitizeId)
            )
            val docRef = db.collection("microdramas").document(microdramaId)
            val exists = docRef.get().await().exists()
            if (isNew && !exists) {
                docRef.set(cleanMicrodrama.toCreateMap()).await()
            } else {
                docRef.update(cleanMicrodrama.toUpdateMap()).await()
            }
            Result.success(microdramaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMonetizationConfigAsAdmin(config: MonetizationConfig): Result<Unit> {
        val path = "app_config/monetization"
        return try {
            requireUserId()
            val cleanStripeUrl = config.stripeCheckoutUrl.trim()
            if (cleanStripeUrl.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanStripeUrl)) {
                return Result.failure(IllegalArgumentException("La URL de Stripe Checkout debe usar HTTPS válido."))
            }
            val cleanVerifyUrl = config.backendVerifyUrl.trim()
            if (cleanVerifyUrl.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanVerifyUrl)) {
                return Result.failure(IllegalArgumentException("La URL del backend de verificación debe usar HTTPS válido."))
            }
            val cleanPrivacyUrl = config.privacyPolicyUrl.trim()
            if (cleanPrivacyUrl.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanPrivacyUrl)) {
                return Result.failure(IllegalArgumentException("La URL de Política de Privacidad debe usar HTTPS válido."))
            }
            val cleanTermsUrl = config.termsOfServiceUrl.trim()
            if (cleanTermsUrl.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanTermsUrl)) {
                return Result.failure(IllegalArgumentException("La URL de Términos de Servicio debe usar HTTPS válido."))
            }
            val docRef = db.collection("app_config").document("monetization")
            docRef.set(
                mapOf(
                    "adsTestMode" to config.adsTestMode,
                    "firstInterstitialActions" to config.firstInterstitialActions.coerceIn(1L, 100L),
                    "repeatInterstitialActions" to config.repeatInterstitialActions.coerceIn(1L, 200L),
                    "adOnSeriesSwitch" to config.adOnSeriesSwitch,
                    "monthlyPriceCents" to config.monthlyPriceCents.coerceIn(0L, 100000L),
                    "annualPriceCents" to config.annualPriceCents.coerceIn(0L, 500000L),
                    "singleEpisodePriceCents" to config.singleEpisodePriceCents.coerceIn(0L, 50000L),
                    "stripeConfigured" to config.stripeConfigured,
                    "rewardedAdsEnabled" to config.rewardedAdsEnabled,
                    "dailyRewardedAdLimit" to config.dailyRewardedAdLimit.coerceIn(1L, 50L),
                    "defaultEpisodeCoinCost" to config.defaultEpisodeCoinCost.coerceIn(1L, 1000L),
                    "admobBannerUnitId" to config.admobBannerUnitId.trim().take(120),
                    "admobInterstitialUnitId" to config.admobInterstitialUnitId.trim().take(120),
                    "admobRewardedUnitId" to config.admobRewardedUnitId.trim().take(120),
                    "stripeCheckoutUrl" to cleanStripeUrl.take(500),
                    "backendVerifyUrl" to cleanVerifyUrl.take(500),
                    "privacyPolicyUrl" to cleanPrivacyUrl.take(500),
                    "termsOfServiceUrl" to cleanTermsUrl.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAdminUsers(): Result<List<UserProfile>> {
        return try {
            requireUserId()
            val snaps = db.collection("users")
                .limit(200L)
                .get()
                .await()
            Result.success(snaps.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    suspend fun fetchAdminUsersPage(
        lastVisible: DocumentSnapshot? = null,
        pageSize: Long = 40L
    ): Result<PagedResult<UserProfile>> {
        val safePageSize = pageSize.coerceIn(1L, 100L)
        return try {
            requireUserId()
            var query: Query = db.collection("users")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safePageSize)
            if (lastVisible != null) {
                query = query.startAfter(lastVisible)
            }
            val snaps = query.get().await()
            Result.success(
                PagedResult(
                    items = snaps.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                    lastSnapshot = snaps.documents.lastOrNull(),
                    hasMore = snaps.size().toLong() >= safePageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    suspend fun fetchAdminPayments(): Result<List<PaymentRecord>> {
        return try {
            requireUserId()
            val groupResult = runCatching {
                db.collectionGroup("payments")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(250L)
                    .get()
                    .await()
                    .toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            if (groupResult.isSuccess) {
                return Result.success(groupResult.getOrThrow())
            }
            val usersSnap = db.collection("users").limit(100L).get().await()
            val allPayments = mutableListOf<PaymentRecord>()
            for (userDoc in usersSnap.documents) {
                val paymentsSnap = userDoc.reference.collection("payments").limit(50L).get().await()
                allPayments.addAll(
                    paymentsSnap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
            }
            Result.success(allPayments.sortedByDescending { it.createdAt?.seconds ?: 0L })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/*/payments")
            Result.failure(e)
        }
    }

    suspend fun verifyOrRejectPaymentAsAdmin(
        targetUserId: String,
        payment: PaymentRecord,
        newStatus: String
    ): Result<Unit> {
        val cleanTargetUid = sanitizeId(targetUserId)
        val cleanPaymentId = sanitizeId(payment.id)
        val path = "users/$cleanTargetUid/payments/$cleanPaymentId"
        val normalizedStatus = when (newStatus.trim().lowercase()) {
            "verified" -> "verified"
            "pending_verification" -> "pending_verification"
            else -> "failed"
        }
        return try {
            requireUserId()
            val userDocRef = db.collection("users").document(cleanTargetUid)
            val paymentRef = userDocRef.collection("payments").document(cleanPaymentId)
            val existingSnap = paymentRef.get().await()
            val wasAlreadyVerified = existingSnap.getString("status") == "verified"

            paymentRef.update(
                mapOf(
                    "status" to normalizedStatus,
                    "providerReference" to payment.providerReference.ifBlank { "admin_verified" }.take(980)
                )
            ).await()

            if (normalizedStatus == "verified" && !wasAlreadyVerified) {
                when (payment.itemType) {
                    "subscription" -> {
                        val plan = if (payment.itemId == "annual") "annual" else "monthly"
                        val subId = "sub_${sanitizeId(payment.itemId)}"
                        val subRef = userDocRef.collection("subscriptions").document(subId)
                        val durationDays = if (plan == "annual") 365L else 30L
                        val endTs = com.google.firebase.Timestamp(
                            java.util.Date(System.currentTimeMillis() + durationDays * 86_400_000L)
                        )
                        if (subRef.get().await().exists()) {
                            subRef.update(
                                mapOf(
                                    "plan" to plan,
                                    "status" to "active",
                                    "endDate" to endTs
                                )
                            ).await()
                        } else {
                            subRef.set(
                                mapOf(
                                    "userId" to cleanTargetUid,
                                    "plan" to plan,
                                    "status" to "active",
                                    "startDate" to FieldValue.serverTimestamp(),
                                    "endDate" to endTs
                                )
                            ).await()
                        }
                    }
                    "coins" -> {
                        val coinsToCredit = com.example.model.ChispaCoinEconomy.coinsForPackItem(payment.itemId)
                        val walletRef = userDocRef.collection("wallet").document("main")
                        db.runTransaction { tx ->
                            val walletSnap = tx.get(walletRef)
                            val prevBalance = walletSnap.getLong("coinBalance") ?: 0L
                            val prevStreak = walletSnap.getLong("checkInStreak") ?: 0L
                            val prevDate = walletSnap.getString("lastCheckInDate") ?: ""
                            val prevUnlocked = (walletSnap.get("unlockedEpisodeIds") as? List<*>)
                                ?.mapNotNull { it as? String }
                                .orEmpty()
                            val nextBalance = (prevBalance + coinsToCredit).coerceIn(0L, 1_000_000L)
                            if (walletSnap.exists()) {
                                tx.update(
                                    walletRef,
                                    mapOf(
                                        "coinBalance" to nextBalance,
                                        "checkInStreak" to prevStreak.coerceIn(0L, 7L),
                                        "lastCheckInDate" to prevDate.take(20),
                                        "unlockedEpisodeIds" to prevUnlocked.take(1000),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            } else {
                                tx.set(
                                    walletRef,
                                    mapOf(
                                        "userId" to cleanTargetUid,
                                        "coinBalance" to nextBalance,
                                        "checkInStreak" to 0L,
                                        "lastCheckInDate" to "",
                                        "unlockedEpisodeIds" to emptyList<String>(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            null
                        }.await()
                    }
                    "episode" -> {
                        val unlockedEpId = sanitizeId(payment.itemId)
                        val walletRef = userDocRef.collection("wallet").document("main")
                        db.runTransaction { tx ->
                            val walletSnap = tx.get(walletRef)
                            val prevBalance = walletSnap.getLong("coinBalance") ?: 0L
                            val prevStreak = walletSnap.getLong("checkInStreak") ?: 0L
                            val prevDate = walletSnap.getString("lastCheckInDate") ?: ""
                            val prevUnlocked = (walletSnap.get("unlockedEpisodeIds") as? List<*>)
                                ?.mapNotNull { it as? String }
                                .orEmpty()
                            val updatedUnlocked = (prevUnlocked + unlockedEpId).distinct().take(1000)
                            if (walletSnap.exists()) {
                                tx.update(
                                    walletRef,
                                    mapOf(
                                        "coinBalance" to prevBalance.coerceIn(0L, 1_000_000L),
                                        "checkInStreak" to prevStreak.coerceIn(0L, 7L),
                                        "lastCheckInDate" to prevDate.take(20),
                                        "unlockedEpisodeIds" to updatedUnlocked,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            } else {
                                tx.set(
                                    walletRef,
                                    mapOf(
                                        "userId" to cleanTargetUid,
                                        "coinBalance" to 0L,
                                        "checkInStreak" to 0L,
                                        "lastCheckInDate" to "",
                                        "unlockedEpisodeIds" to updatedUnlocked,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            null
                        }.await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setUserBlockedAsAdmin(targetUserId: String, blocked: Boolean): Result<Unit> {
        val cleanTargetUid = sanitizeId(targetUserId)
        val path = "users/$cleanTargetUid"
        return try {
            requireUserId()
            db.collection("users").document(cleanTargetUid).update(
                mapOf(
                    "blocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchRealAnalyticsSummary(backendVerifyUrl: String = ""): Result<AnalyticsSummary> {
        return try {
            requireUserId()
            // 1. Prefer server-side aggregated summary endpoint when Cloud Functions URL is configured
            if (ChispaPaymentVerifier.deriveEndpointUrl(backendVerifyUrl, "getAdminAnalyticsSummary") != null) {
                val serverRes = ChispaPaymentVerifier.fetchServerAnalyticsSummary(
                    backendVerifyUrl = backendVerifyUrl,
                    user = auth.currentUser
                )
                if (serverRes.isSuccess) {
                    return serverRes
                }
                serverRes.exceptionOrNull()?.let { err ->
                    ChispaTelemetry.recordNonFatal("analytics", "Server analytics summary fallback triggered", err)
                }
            }

            // 2. Try single pre-aggregated summary document maintained by onAnalyticsEventCreated
            val summarySnap = runCatching {
                db.collection("analytics_summaries").document("global").get().await()
            }.getOrNull()
            if (summarySnap != null && summarySnap.exists()) {
                val doc = summarySnap.toObject(AnalyticsSummaryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (doc != null && (doc.registeredUsers > 0L || doc.totalPlaybacks > 0L || doc.verifiedRevenueCents > 0L)) {
                    return Result.success(doc.toAnalyticsSummary())
                }
            }

            // 3. Bounded fallback for cold-start / unseeded backend
            val usersSnap = db.collection("users").limit(200L).get().await()
            val users = usersSnap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val eventsSnap = db.collection("analytics_events").limit(500L).get().await()
            val events = eventsSnap.toObjects(AnalyticsEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val episodesSnap = db.collection("episodes").limit(500L).get().await()
            val episodes = episodesSnap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val episodeById = episodes.associateBy { it.id }

            var verifiedRevenueCents = 0L
            var coinPurchasesCount = 0
            val activeSubscribers = mutableSetOf<String>()
            val convertedUsers = mutableSetOf<String>()
            val revenueBySeriesMap = mutableMapOf<String, Long>()

            for (userDoc in usersSnap.documents) {
                val paySnap = userDoc.reference.collection("payments").limit(50L).get().await()
                val payments = paySnap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                payments.filter { it.status == "verified" }.forEach { pay ->
                    verifiedRevenueCents += pay.amountCents
                    convertedUsers.add(userDoc.id)
                    if (pay.itemType == "coins") coinPurchasesCount++
                    if (pay.itemType == "episode") {
                        val sId = episodeById[pay.itemId]?.seriesId ?: pay.itemId.substringBefore("_ep_")
                        revenueBySeriesMap[sId] = (revenueBySeriesMap[sId] ?: 0L) + pay.amountCents
                    }
                }
                val subSnap = userDoc.reference.collection("subscriptions").limit(10L).get().await()
                val subs = subSnap.toObjects(Subscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (subs.any { it.status == "active" }) {
                    convertedUsers.add(userDoc.id)
                    activeSubscribers.add(userDoc.id)
                }
            }

            val starts = events.count { it.eventType == "episode_start" }
            val completes = events.count { it.eventType == "episode_complete" }
            val abandons = events.count { it.eventType == "episode_abandon" }
            val activeUsers = events.map { it.userId }.distinct().size
            val totalWatchSec = events.sumOf { it.watchedSeconds.coerceAtLeast(0L) }
            val watchValues = events.filter { it.watchedSeconds > 0 }.map { it.watchedSeconds.toInt() }
            val avgWatch = if (watchValues.isEmpty()) 0 else watchValues.sum() / watchValues.size

            val retentionByEp = events
                .filter { it.eventType == "episode_start" || it.eventType == "episode_complete" }
                .mapNotNull { evt ->
                    val epNum = episodeById[evt.episodeId]?.episodeNumber
                        ?: Regex("_ep_(\\d+)$").find(evt.episodeId)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    epNum?.let { it to 1 }
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { it.value.sum() }
                .toSortedMap()

            val seriesPopularity = events
                .filter { it.seriesId.isNotBlank() }
                .groupBy { it.seriesId }
                .mapValues { it.value.size }
                .toList()
                .sortedByDescending { it.second }

            val registered = usersSnap.size()
            val conversionRate = if (registered > 0) (activeSubscribers.size.toDouble() / registered.toDouble()) * 100.0 else 0.0

            Result.success(
                AnalyticsSummary(
                    registeredUsers = registered,
                    activeUsers = activeUsers,
                    subscribersCount = activeSubscribers.size,
                    blockedUsersCount = users.count { it.blocked },
                    totalPlaybacks = starts,
                    completedEpisodes = completes,
                    averageWatchSeconds = avgWatch,
                    totalWatchSeconds = totalWatchSec,
                    abandonCount = abandons,
                    premiumConversions = convertedUsers.size,
                    conversionRatePct = conversionRate,
                    coinPurchasesCount = coinPurchasesCount,
                    verifiedRevenueCents = verifiedRevenueCents,
                    retentionByEpisode = retentionByEp,
                    popularSeriesIds = seriesPopularity,
                    revenueBySeries = revenueBySeriesMap.toList().sortedByDescending { it.second }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "analytics_events")
            Result.failure(e)
        }
    }

    suspend fun submitContentReport(
        userId: String,
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        details: String
    ): Result<String> {
        val cleanUid = sanitizeId(userId)
        val cleanTargetId = sanitizeId(targetId)
        val cleanTargetType = when (targetType.lowercase()) {
            "episode" -> "episode"
            "microdrama" -> "microdrama"
            else -> "series"
        }
        val reportId = "rep_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val path = "content_reports/$reportId"
        return try {
            val uid = requireUserId()
            if (uid != cleanUid) {
                return Result.failure(IllegalStateException("Sesión no coincide con el autor de la denuncia."))
            }
            val payload = mutableMapOf<String, Any>(
                "reporterUid" to uid,
                "targetType" to cleanTargetType,
                "targetId" to cleanTargetId,
                "targetTitle" to targetTitle.trim().take(160).ifBlank { cleanTargetId },
                "reason" to reason.trim().take(80).ifBlank { "Otro motivo" },
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanDetails = details.trim().take(1000)
            if (cleanDetails.isNotEmpty()) {
                payload["details"] = cleanDetails
            }
            db.collection("content_reports").document(reportId).set(payload).await()
            Result.success(reportId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAdminContentReports(): Result<List<ContentReport>> {
        return try {
            requireUserId()
            val snaps = db.collection("content_reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100L)
                .get()
                .await()
            Result.success(
                snaps.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "content_reports")
            Result.failure(e)
        }
    }

    suspend fun resolveContentReportAsAdmin(
        report: ContentReport,
        newStatus: String,
        resolutionNote: String,
        hideTarget: Boolean
    ): Result<Unit> {
        val cleanReportId = sanitizeId(report.id)
        val normalizedStatus = when (newStatus.lowercase()) {
            "hidden" -> "hidden"
            "dismissed" -> "dismissed"
            "open" -> "open"
            else -> "resolved"
        }
        val path = "content_reports/$cleanReportId"
        return try {
            requireUserId()
            db.collection("content_reports").document(cleanReportId).update(
                mapOf(
                    "status" to if (hideTarget) "hidden" else normalizedStatus,
                    "resolutionNote" to resolutionNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (hideTarget && report.targetId.isNotBlank()) {
                val targetCollection = when (report.targetType.lowercase()) {
                    "episode" -> "episodes"
                    "microdrama" -> "microdramas"
                    else -> "series"
                }
                val cleanTargetId = sanitizeId(report.targetId)
                db.collection(targetCollection).document(cleanTargetId).update(
                    mapOf(
                        "visibility" to "hidden",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String? = null
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val currentUid = auth.currentUser?.uid
        if (expectedUid == null || currentUid == expectedUid) {
            handleFirestoreError(firestoreError ?: error, op, path)
        }
    }
}
