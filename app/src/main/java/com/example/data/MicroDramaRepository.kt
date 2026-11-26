package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChispaCdnValidator
import com.example.model.MicroDrama
import com.example.model.Microdrama
import com.example.model.UiState
import com.example.model.UserMicroDramaFavorite
import com.example.model.UserMicroDramaLikeItem
import com.example.model.UserMicroDramaListItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repositorio dedicado a la gestión de MicroDramas en Cloud Firestore.
 *
 * Cumple con las invariantes de seguridad y ciclo de vida de CHISPA:
 * - Usa la base de datos nominal `R.string.firestore_database_id` (nunca `(default)`).
 * - Exige autenticación previa con Google via [requireUserId] (sin autenticación anónima).
 * - Se suscribe a cambios en tiempo real con `Query.snapshots()` y combina la colección
 *   pública `/microdramas` con `/users/{uid}/favorite_microdramas` para hidratar [MicroDrama.favorite].
 * - Usa `ServerTimestampBehavior.ESTIMATE` para escrituras locales pendientes.
 * - Maneja errores estructuradamente mediante [handleFirestoreError] y propaga [Result] o [UiState].
 */
class MicroDramaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("El usuario debe iniciar sesión con Google para consultar MicroDramas.")
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { UUID.randomUUID().toString().replace("-", "_") }
    }

    companion object {
        const val MICRODRAMAS_STREAM_LIMIT = 100L
        const val USER_MARKER_STREAM_LIMIT = 150L
    }

    /**
     * Observa en tiempo real la lista de MicroDramas públicos, combinada con el estado de
     * favoritos del usuario autenticado (`/users/{uid}/favorite_microdramas`).
     */
    fun observeMicroDramas(): Flow<List<MicroDrama>> = flow {
        val uid = requireUserId()
        val dramasPath = "microdramas"
        val favoritesPath = "users/$uid/favorite_microdramas"
        val myListPath = "users/$uid/my_list_microdramas"

        val dramasFlow = db.collection(dramasPath)
            .whereEqualTo("visibility", "public")
            .limit(MICRODRAMAS_STREAM_LIMIT)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Microdrama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, dramasPath, uid)
                throw error
            }

        val favoritesFlow = db.collection("users").document(uid)
            .collection("favorite_microdramas")
            .limit(USER_MARKER_STREAM_LIMIT)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserMicroDramaFavorite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associate { it.microdramaId.ifBlank { it.id } to it.favorite }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, favoritesPath, uid)
                throw error
            }

        val myListFlow = db.collection("users").document(uid)
            .collection("my_list_microdramas")
            .limit(USER_MARKER_STREAM_LIMIT)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserMicroDramaListItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.microdramaId.ifBlank { it.id } }
                    .filter { it.isNotBlank() }
                    .toSet()
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, myListPath, uid)
                throw error
            }

        emitAll(
            combine(dramasFlow, favoritesFlow, myListFlow) { dramas, favoritesById, myListIds ->
                dramas
                    .map { drama ->
                        val isFav = favoritesById[drama.id] == true
                        val inList = drama.id in myListIds
                        drama.copy(
                            category = drama.effectiveCategory,
                            favorite = isFav,
                            inMyList = inList
                        )
                    }
                    .sortedWith(
                        compareByDescending<MicroDrama> { it.createdAt?.seconds ?: 0L }
                            .thenBy { it.episodeNumber ?: Long.MAX_VALUE }
                            .thenBy { it.title }
                    )
            }
        )
    }

    suspend fun fetchMicroDramasPage(
        lastVisible: DocumentSnapshot? = null,
        pageSize: Long = 20L
    ): Result<PagedResult<MicroDrama>> {
        val safePageSize = pageSize.coerceIn(1L, 100L)
        return try {
            requireUserId()
            var query: Query = db.collection("microdramas")
                .whereEqualTo("visibility", "public")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safePageSize)
            if (lastVisible != null) {
                query = query.startAfter(lastVisible)
            }
            val snap = query.get().await()
            val items = snap.toObjects(Microdrama::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { it.copy(category = it.effectiveCategory) }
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
            handleFirestoreError(e, OperationType.LIST, "microdramas")
            Result.failure(e)
        }
    }

    /**
     * Alias semántico para suscribirse a la lista de dramas en tiempo real como [UiState].
     */
    fun observeMicroDramasState(): Flow<UiState<List<MicroDrama>>> =
        observeMicroDramas()
            .map<List<MicroDrama>, UiState<List<MicroDrama>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar los MicroDramas."))
            }

    /**
     * Suscripción en tiempo real filtrada por categoría (p. ej. "Romance", "Drama", "Venganza").
     */
    fun observeMicroDramasByCategory(category: String): Flow<List<MicroDrama>> {
        val cleanCategory = category.trim()
        return observeMicroDramas().map { dramas ->
            if (cleanCategory.isBlank() || cleanCategory.equals("Todas", ignoreCase = true)) {
                dramas
            } else {
                dramas.filter { drama ->
                    drama.effectiveCategory.equals(cleanCategory, ignoreCase = true) ||
                        drama.genre.equals(cleanCategory, ignoreCase = true) ||
                        drama.metadata.tags.any { it.equals(cleanCategory, ignoreCase = true) }
                }
            }
        }
    }

    /**
     * Suscripción en tiempo real exclusivamente a los MicroDramas marcados como favoritos.
     */
    fun observeFavoriteMicroDramas(): Flow<List<MicroDrama>> =
        observeMicroDramas().map { dramas -> dramas.filter { it.favorite } }

    /**
     * Actualiza en Firestore el estado de favorito de un MicroDrama para el usuario autenticado
     * en `/users/{uid}/favorite_microdramas/{microdramaId}`.
     */
    suspend fun updateFavoriteStatus(microdramaId: String, isFavorite: Boolean): Result<Unit> {
        val trimmedId = microdramaId.trim()
        if (trimmedId.isBlank()) {
            return Result.failure(IllegalArgumentException("El identificador del MicroDrama no puede estar vacío."))
        }
        val cleanId = sanitizeId(trimmedId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorite_microdramas/$cleanId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("favorite_microdramas")
                .document(cleanId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "microdramaId" to cleanId,
                        "favorite" to isFavorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "favorite" to isFavorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Alterna el estado de favorito de un [MicroDrama] y devuelve el nuevo estado booleano.
     */
    suspend fun toggleFavorite(microdrama: MicroDrama): Result<Boolean> {
        val nextFavorite = !microdrama.favorite
        return updateFavoriteStatus(microdrama.id, nextFavorite).map { nextFavorite }
    }

    /**
     * Observa en tiempo real los IDs de MicroDramas guardados en "Mi lista" para ver más tarde
     * en `/users/{uid}/my_list_microdramas`.
     */
    fun observeMyListMicroDramaIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val myListPath = "users/$uid/my_list_microdramas"
        emitAll(
            db.collection("users").document(uid)
                .collection("my_list_microdramas")
                .limit(USER_MARKER_STREAM_LIMIT)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserMicroDramaListItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.microdramaId.ifBlank { it.id } }
                        .filter { it.isNotBlank() }
                        .toSet()
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, myListPath, uid)
                    throw error
                }
        )
    }

    /**
     * Observa en tiempo real los MicroDramas guardados en "Mi lista", ordenados por fecha
     * de añadido más reciente primero (`addedAt` descendente).
     */
    fun observeMyListMicroDramas(): Flow<List<MicroDrama>> = flow {
        val uid = requireUserId()
        val myListPath = "users/$uid/my_list_microdramas"
        val itemsFlow = db.collection("users").document(uid)
            .collection("my_list_microdramas")
            .limit(USER_MARKER_STREAM_LIMIT)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserMicroDramaListItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associate { it.microdramaId.ifBlank { it.id } to (it.addedAt?.seconds ?: 0L) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, myListPath, uid)
                throw error
            }

        emitAll(
            combine(observeMicroDramas(), itemsFlow) { dramas, addedAtById ->
                dramas
                    .filter { it.id in addedAtById || it.inMyList }
                    .map { it.copy(inMyList = true) }
                    .sortedByDescending { addedAtById[it.id] ?: 0L }
            }
        )
    }

    /**
     * Observa "Mi lista" de MicroDramas envuelta en [UiState].
     */
    fun observeMyListMicroDramasState(): Flow<UiState<List<MicroDrama>>> =
        observeMyListMicroDramas()
            .map<List<MicroDrama>, UiState<List<MicroDrama>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: "No se pudo cargar Mi lista."))
            }

    /**
     * Añade o elimina un MicroDrama de "Mi lista" en Firestore (`/users/{uid}/my_list_microdramas/{microdramaId}`).
     */
    suspend fun setMicroDramaInMyList(microdramaId: String, inMyList: Boolean): Result<Unit> {
        val trimmedId = microdramaId.trim()
        if (trimmedId.isBlank()) {
            return Result.failure(IllegalArgumentException("El identificador del MicroDrama no puede estar vacío."))
        }
        val cleanId = sanitizeId(trimmedId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/my_list_microdramas/$cleanId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("my_list_microdramas")
                .document(cleanId)
            docPath = docRef.path
            if (inMyList) {
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "microdramaId" to cleanId,
                            "addedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (inMyList) OperationType.CREATE else OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addToMyList(microdramaId: String): Result<Unit> =
        setMicroDramaInMyList(microdramaId, inMyList = true)

    suspend fun removeFromMyList(microdramaId: String): Result<Unit> =
        setMicroDramaInMyList(microdramaId, inMyList = false)

    suspend fun toggleMyList(microdrama: MicroDrama): Result<Boolean> {
        val nextInList = !microdrama.inMyList
        return setMicroDramaInMyList(microdrama.id, nextInList).map { nextInList }
    }

    /**
     * Observa en tiempo real los IDs de MicroDramas a los que el usuario autenticado
     * ha dado "Me gusta" (`/users/{uid}/microdrama_likes`).
     */
    fun observeUserLikedMicroDramaIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val likesPath = "users/$uid/microdrama_likes"
        emitAll(
            db.collection("users").document(uid)
                .collection("microdrama_likes")
                .limit(USER_MARKER_STREAM_LIMIT)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserMicroDramaLikeItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.microdramaId.ifBlank { it.id } }
                        .filter { it.isNotBlank() }
                        .toSet()
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, likesPath, uid)
                    throw error
                }
        )
    }

    /**
     * Actualiza atómicamente en Firestore `/users/{uid}/microdrama_likes/{microdramaId}` y
     * `/microdramas/{microdramaId}.likesCount` (+1/-1) usando la identidad de Firebase Auth.
     */
    suspend fun toggleMicroDramaLike(microdramaId: String, liked: Boolean): Result<Long> {
        val trimmedId = microdramaId.trim()
        if (trimmedId.isBlank()) {
            return Result.failure(IllegalArgumentException("El identificador del MicroDrama no puede estar vacío."))
        }
        val cleanId = sanitizeId(trimmedId)
        var docPath = "microdramas/$cleanId"
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("users").document(uid)
                .collection("microdrama_likes")
                .document(cleanId)
            val dramaRef = db.collection("microdramas").document(cleanId)
            docPath = dramaRef.path
            val updatedLikes = db.runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val dramaSnap = tx.get(dramaRef)
                val currentLikes = (dramaSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                val alreadyLiked = likeSnap.exists()
                if (liked && !alreadyLiked) {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "microdramaId" to cleanId,
                            "likedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (dramaSnap.exists()) {
                        val nextLikes = (currentLikes + 1L).coerceAtMost(100_000_000L)
                        tx.update(
                            dramaRef,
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
                    if (dramaSnap.exists() && currentLikes > 0L) {
                        val nextLikes = (currentLikes - 1L).coerceAtLeast(0L)
                        tx.update(
                            dramaRef,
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
            Result.success(updatedLikes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Crea o actualiza un MicroDrama en `/microdramas/{microdramaId}` (restringido por reglas a administradores).
     */
    suspend fun saveMicroDramaAsAdmin(microdrama: MicroDrama, isNew: Boolean): Result<String> {
        val microdramaId = sanitizeId(microdrama.id.ifBlank { "microdrama_${System.currentTimeMillis()}" })
        val path = "microdramas/$microdramaId"
        return try {
            requireUserId()
            val cleanVideoUrl = microdrama.videoUrl.trim()
            if (!ChispaCdnValidator.isValidHttpsUrl(cleanVideoUrl)) {
                return Result.failure(IllegalArgumentException("La URL de vídeo del MicroDrama debe usar HTTPS válido."))
            }
            val cleanThumb = microdrama.effectiveThumbnailUrl?.trim()?.ifBlank { null }
            if (cleanThumb != null && !ChispaCdnValidator.isValidHttpsUrl(cleanThumb)) {
                return Result.failure(IllegalArgumentException("La URL de miniatura debe usar HTTPS válido."))
            }
            val cleanDrama = microdrama.copy(
                id = microdramaId,
                videoUrl = cleanVideoUrl,
                thumbnailUrl = cleanThumb,
                category = microdrama.effectiveCategory,
                seriesId = microdrama.seriesId?.trim()?.ifBlank { null }?.let(::sanitizeId)
            )
            val docRef = db.collection("microdramas").document(microdramaId)
            val exists = docRef.get().await().exists()
            if (isNew && !exists) {
                docRef.set(cleanDrama.toCreateMap()).await()
            } else {
                docRef.update(cleanDrama.toUpdateMap()).await()
            }
            Result.success(microdramaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Elimina un MicroDrama del catálogo `/microdramas/{microdramaId}` (restringido por reglas a administradores).
     */
    suspend fun deleteMicroDramaAsAdmin(microdramaId: String): Result<Unit> {
        val cleanId = sanitizeId(microdramaId)
        val path = "microdramas/$cleanId"
        return try {
            requireUserId()
            db.collection("microdramas").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        observedUid: String?
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (observedUid == null || auth.currentUser?.uid == observedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
