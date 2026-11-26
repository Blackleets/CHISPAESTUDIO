package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.Date

/**
 * Alias de compatibilidad para referenciar el modelo con notación PascalCase (`MicroDrama`).
 */
typealias MicroDrama = Microdrama

/**
 * Serializador Kotlinx para [Timestamp] nullable de Firebase Firestore,
 * representando la marca temporal como milisegundos epoch UTC en JSON.
 */
object FirestoreTimestampNullableSerializer : KSerializer<Timestamp?> {
    private val delegate = Long.serializer().nullable
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Timestamp?) {
        val millis = value?.toDate()?.time
        encoder.encodeSerializableValue(delegate, millis)
    }

    override fun deserialize(decoder: Decoder): Timestamp? {
        val millis = decoder.decodeSerializableValue(delegate) ?: return null
        return Timestamp(Date(millis))
    }
}

/**
 * Categorías oficiales de catálogo para MicroDramas en CHISPA.
 */
@Serializable
enum class MicroDramaCategory(val displayName: String, val firestoreValue: String) {
    ROMANCE("Romance", "Romance"),
    DRAMA("Drama", "Drama"),
    TRAICION("Traición", "Traición"),
    VENGANZA("Venganza", "Venganza"),
    MILLONARIOS("Millonarios", "Millonarios"),
    MAFIA("Mafia", "Mafia"),
    SUSPENSE("Suspense", "Suspense"),
    FANTASIA("Fantasía", "Fantasía"),
    CIENCIA_FICCION("Ciencia ficción", "Ciencia ficción"),
    TERROR("Terror", "Terror"),
    ACCION("Acción", "Acción"),
    FAMILIAR("Historias familiares", "Historias familiares");

    companion object {
        fun fromValue(raw: String?): MicroDramaCategory {
            val normalized = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.firestoreValue.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            } ?: DRAMA
        }
    }
}

/**
 * Metadatos audiovisuales y de catálogo para un MicroDrama vertical 9:16.
 * Incluye constructor sin argumentos, `@Keep` y `@IgnoreExtraProperties` para Firestore.
 */
@Keep
@IgnoreExtraProperties
@Serializable
data class MicroDramaMetadata(
    @get:PropertyName("durationSeconds")
    @SerialName("durationSeconds")
    val durationSeconds: Long = 90L,

    @get:PropertyName("aspectRatio")
    @SerialName("aspectRatio")
    val aspectRatio: String = "9:16",

    @get:PropertyName("language")
    @SerialName("language")
    val language: String = "Español",

    @get:PropertyName("releaseYear")
    @SerialName("releaseYear")
    val releaseYear: Int = 2025,

    @get:PropertyName("director")
    @SerialName("director")
    val director: String = "",

    @get:PropertyName("cast")
    @SerialName("cast")
    val cast: List<String> = emptyList(),

    @get:PropertyName("tags")
    @SerialName("tags")
    val tags: List<String> = emptyList(),

    @get:PropertyName("ageRating")
    @SerialName("ageRating")
    val ageRating: String = "+13",

    @get:PropertyName("thumbnailUrl")
    @SerialName("thumbnailUrl")
    val thumbnailUrl: String? = null,

    @get:PropertyName("seriesId")
    @SerialName("seriesId")
    val seriesId: String? = null,

    @get:PropertyName("episodeNumber")
    @SerialName("episodeNumber")
    val episodeNumber: Long? = null
) {
    fun toFirestoreMap(): Map<String, Any> = buildMap {
        put("durationSeconds", durationSeconds.coerceIn(1L, 3600L))
        put("aspectRatio", aspectRatio.trim().take(16).ifBlank { "9:16" })
        put("language", language.trim().take(40).ifBlank { "Español" })
        put("releaseYear", releaseYear.coerceIn(1990, 2100))
        director.trim().takeIf { it.isNotBlank() }?.let { put("director", it.take(120)) }
        if (cast.isNotEmpty()) {
            put("cast", cast.mapNotNull { it.trim().take(80).takeIf(String::isNotBlank) }.take(20))
        }
        if (tags.isNotEmpty()) {
            put("tags", tags.mapNotNull { it.trim().take(40).takeIf(String::isNotBlank) }.take(20))
        }
        put("ageRating", ageRating.trim().take(16).ifBlank { "+13" })
        thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }?.let { put("thumbnailUrl", it.take(1000)) }
        seriesId?.trim()?.takeIf { it.isNotBlank() }?.let { put("seriesId", it.take(128)) }
        episodeNumber?.let { put("episodeNumber", it.coerceIn(1L, 500L)) }
    }
}

/**
 * Estado de favorito por usuario almacenado en `/users/{userId}/favorite_microdramas/{microdramaId}`.
 */
@Keep
@IgnoreExtraProperties
@Serializable
data class UserMicroDramaFavorite(
    @DocumentId
    @SerialName("id")
    val id: String = "",

    @get:PropertyName("userId")
    @SerialName("userId")
    val userId: String = "",

    @get:PropertyName("microdramaId")
    @SerialName("microdramaId")
    val microdramaId: String = "",

    @get:PropertyName("favorite")
    @SerialName("favorite")
    val favorite: Boolean = true,

    @ServerTimestamp
    @Serializable(with = FirestoreTimestampNullableSerializer::class)
    @get:PropertyName("updatedAt")
    @SerialName("updatedAt")
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isFavorite: Boolean
        get() = favorite
}

/**
 * Elemento guardado en "Mi lista" por usuario para ver más tarde en
 * `/users/{userId}/my_list_microdramas/{microdramaId}`.
 */
@Keep
@IgnoreExtraProperties
@Serializable
data class UserMicroDramaListItem(
    @DocumentId
    @SerialName("id")
    val id: String = "",

    @get:PropertyName("userId")
    @SerialName("userId")
    val userId: String = "",

    @get:PropertyName("microdramaId")
    @SerialName("microdramaId")
    val microdramaId: String = "",

    @ServerTimestamp
    @Serializable(with = FirestoreTimestampNullableSerializer::class)
    @get:PropertyName("addedAt")
    @SerialName("addedAt")
    val addedAt: Timestamp? = null
)

/**
 * Modelo de datos para un MicroDrama en Firestore (`/microdramas/{microdramaId}`)
 * y serialización JSON (`kotlinx.serialization`).
 *
 * Incluye campos de metadatos ([metadata], [durationSeconds], [thumbnailUrl], [seriesId],
 * [episodeNumber]), URL de vídeo ([videoUrl]), categoría ([category], [genre]) y estado
 * de favoritos ([favorite], [favoriteCount]).
 */
@Keep
@IgnoreExtraProperties
@Serializable
data class Microdrama(
    @DocumentId
    @SerialName("id")
    val id: String = "",

    @get:PropertyName("title")
    @SerialName("title")
    val title: String = "",

    @get:PropertyName("videoUrl")
    @SerialName("videoUrl")
    val videoUrl: String = "",

    @get:PropertyName("description")
    @SerialName("description")
    val description: String = "",

    @get:PropertyName("genre")
    @SerialName("genre")
    val genre: String = "",

    @get:PropertyName("category")
    @SerialName("category")
    val category: String = "",

    @get:PropertyName("thumbnailUrl")
    @SerialName("thumbnailUrl")
    val thumbnailUrl: String? = null,

    @get:PropertyName("durationSeconds")
    @SerialName("durationSeconds")
    val durationSeconds: Long = 90L,

    @get:PropertyName("seriesId")
    @SerialName("seriesId")
    val seriesId: String? = null,

    @get:PropertyName("episodeNumber")
    @SerialName("episodeNumber")
    val episodeNumber: Long? = null,

    @get:PropertyName("favorite")
    @SerialName("favorite")
    val favorite: Boolean = false,

    @get:PropertyName("inMyList")
    @SerialName("inMyList")
    val inMyList: Boolean = false,

    @get:PropertyName("favoriteCount")
    @SerialName("favoriteCount")
    val favoriteCount: Long = 0L,

    @get:PropertyName("likesCount")
    @SerialName("likesCount")
    val likesCount: Long = 0L,

    @get:PropertyName("metadata")
    @SerialName("metadata")
    val metadata: MicroDramaMetadata = MicroDramaMetadata(),

    @get:PropertyName("visibility")
    @SerialName("visibility")
    val visibility: String = "public",

    @ServerTimestamp
    @Serializable(with = FirestoreTimestampNullableSerializer::class)
    @get:PropertyName("createdAt")
    @SerialName("createdAt")
    val createdAt: Timestamp? = null,

    @ServerTimestamp
    @Serializable(with = FirestoreTimestampNullableSerializer::class)
    @get:PropertyName("updatedAt")
    @SerialName("updatedAt")
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val hasValidVideoUrl: Boolean
        get() = ChispaCdnValidator.isValidHttpsUrl(videoUrl)

    @get:Exclude
    val isFavorite: Boolean
        get() = favorite

    @get:Exclude
    val isBookmarked: Boolean
        get() = inMyList

    @get:Exclude
    val effectiveCategory: String
        get() = category.trim().ifBlank { genre.trim() }.ifBlank { "Drama" }

    @get:Exclude
    val effectiveThumbnailUrl: String?
        get() = thumbnailUrl?.takeIf { it.isNotBlank() } ?: metadata.thumbnailUrl?.takeIf { it.isNotBlank() }

    @get:Exclude
    val effectiveDurationSeconds: Long
        get() = if (durationSeconds > 0L) durationSeconds else metadata.durationSeconds

    /**
     * Construye el payload exacto para `create` en `/microdramas/{microdramaId}`,
     * omitiendo `"id"` (gestionado por `@DocumentId`), filtrando nulos opcionales
     * y aplicando `FieldValue.serverTimestamp()`.
     */
    fun toCreateMap(): Map<String, Any> = buildMap {
        val resolvedGenre = genre.trim().ifBlank { category.trim() }.ifBlank { "Drama" }.take(60)
        val resolvedCategory = category.trim().ifBlank { resolvedGenre }.take(60)
        val resolvedThumb = effectiveThumbnailUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
        val resolvedSeriesId = (seriesId ?: metadata.seriesId)?.trim()?.takeIf { it.isNotBlank() }?.take(128)
        val resolvedEpNumber = (episodeNumber ?: metadata.episodeNumber)?.coerceIn(1L, 500L)
        val resolvedDuration = effectiveDurationSeconds.coerceIn(1L, 3600L)

        put("title", title.trim().take(140).ifBlank { "Nuevo microdrama" })
        put("videoUrl", videoUrl.trim().take(1000))
        put("description", description.trim().take(1500).ifBlank { "Sin descripción" })
        put("genre", resolvedGenre)
        put("category", resolvedCategory)
        resolvedThumb?.let { put("thumbnailUrl", it) }
        put("durationSeconds", resolvedDuration)
        resolvedSeriesId?.let { put("seriesId", it) }
        resolvedEpNumber?.let { put("episodeNumber", it) }
        put("favoriteCount", favoriteCount.coerceIn(0L, 100_000_000L))
        put("likesCount", likesCount.coerceIn(0L, 100_000_000L))
        put(
            "metadata",
            metadata.copy(
                durationSeconds = resolvedDuration,
                thumbnailUrl = resolvedThumb,
                seriesId = resolvedSeriesId,
                episodeNumber = resolvedEpNumber
            ).toFirestoreMap()
        )
        put("visibility", if (visibility == "hidden") "hidden" else "public")
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    /**
     * Construye el payload de actualización parcial preservando `createdAt` inmutable.
     */
    fun toUpdateMap(): Map<String, Any> = buildMap {
        val resolvedGenre = genre.trim().ifBlank { category.trim() }.ifBlank { "Drama" }.take(60)
        val resolvedCategory = category.trim().ifBlank { resolvedGenre }.take(60)
        val resolvedThumb = effectiveThumbnailUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
        val resolvedSeriesId = (seriesId ?: metadata.seriesId)?.trim()?.takeIf { it.isNotBlank() }?.take(128)
        val resolvedEpNumber = (episodeNumber ?: metadata.episodeNumber)?.coerceIn(1L, 500L)
        val resolvedDuration = effectiveDurationSeconds.coerceIn(1L, 3600L)

        put("title", title.trim().take(140).ifBlank { "Microdrama" })
        put("videoUrl", videoUrl.trim().take(1000))
        put("description", description.trim().take(1500).ifBlank { "Sin descripción" })
        put("genre", resolvedGenre)
        put("category", resolvedCategory)
        resolvedThumb?.let { put("thumbnailUrl", it) }
        put("durationSeconds", resolvedDuration)
        resolvedSeriesId?.let { put("seriesId", it) }
        resolvedEpNumber?.let { put("episodeNumber", it) }
        put("favoriteCount", favoriteCount.coerceIn(0L, 100_000_000L))
        put("likesCount", likesCount.coerceIn(0L, 100_000_000L))
        put(
            "metadata",
            metadata.copy(
                durationSeconds = resolvedDuration,
                thumbnailUrl = resolvedThumb,
                seriesId = resolvedSeriesId,
                episodeNumber = resolvedEpNumber
            ).toFirestoreMap()
        )
        put("visibility", if (visibility == "hidden") "hidden" else "public")
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        fun fromSeriesAndEpisode(
            series: Series,
            episode: Episode,
            favorite: Boolean = false,
            inMyList: Boolean = false
        ): Microdrama {
            val cleanThumb = series.posterUrl?.trim()?.takeIf { it.isNotBlank() }
            val cleanSeriesId = series.id.ifBlank { episode.seriesId }.ifBlank { null }
            val safeEpNumber = episode.episodeNumber.coerceIn(1L, 500L)
            val safeDuration = episode.durationSeconds.coerceIn(1L, 3600L)
            val resolvedCategory = series.category.ifBlank { "Drama" }
            val castList = series.castSummary
                .split("·", ",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(20)

            return Microdrama(
                id = episode.id,
                title = episode.title.ifBlank { series.title },
                videoUrl = episode.videoUrl,
                description = episode.description.ifBlank { series.description },
                genre = resolvedCategory,
                category = resolvedCategory,
                thumbnailUrl = cleanThumb,
                durationSeconds = safeDuration,
                seriesId = cleanSeriesId,
                episodeNumber = safeEpNumber,
                favorite = favorite,
                inMyList = inMyList,
                favoriteCount = series.popularityScore.coerceAtLeast(0L),
                likesCount = episode.likesCount.coerceAtLeast(series.likesCount).coerceAtLeast(0L),
                metadata = MicroDramaMetadata(
                    durationSeconds = safeDuration,
                    aspectRatio = "9:16",
                    language = "Español",
                    cast = castList,
                    tags = series.tags.take(20),
                    thumbnailUrl = cleanThumb,
                    seriesId = cleanSeriesId,
                    episodeNumber = safeEpNumber
                ),
                visibility = if (episode.visibility == "hidden" || series.visibility == "hidden") "hidden" else "public",
                createdAt = episode.createdAt ?: series.createdAt,
                updatedAt = episode.updatedAt ?: series.updatedAt
            )
        }
    }
}
