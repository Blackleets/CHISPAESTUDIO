package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val avatarUrl: String? = null,
    val role: String = "user",
    val blocked: Boolean = false,
    val gdprConsent: Boolean = false,
    val analyticsOptIn: Boolean = false,
    val notificationsOptIn: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDeviceToken(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fcmToken: String = "",
    val platform: String = "android",
    val locale: String = "es",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Series(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val posterUrl: String? = null,
    val posterKey: String? = null,
    val category: String = "",
    val castSummary: String = "",
    val freeEpisodesCount: Long = 3L,
    val tags: List<String> = emptyList(),
    val status: String = "published", // "published" | "coming_soon" | "draft"
    val visibility: String = "public", // "public" | "hidden"
    val episodeCount: Long = 0L,
    val popularityScore: Long = 0L,
    val likesCount: Long = 0L,
    val featuredRank: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isPlayable: Boolean
        get() = status == "published" && episodeCount > 0L
}

@Keep
@IgnoreExtraProperties
data class Episode(
    @DocumentId val id: String = "",
    val seriesId: String = "",
    val episodeNumber: Long = 1L,
    val title: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val durationSeconds: Long = 90L,
    val premium: Boolean = false,
    val coinCost: Long = 20L,
    val status: String = "pending_video", // "published" | "pending_video" | "in_production" | "pending_approval" | "draft"
    val visibility: String = "public", // "public" | "hidden"
    val scheduledAt: String = "",
    val subtitlesJson: String = "[]",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasRealVideo: Boolean
        get() = ChispaCdnValidator.isValidHttpsUrl(videoUrl) || videoUrl.startsWith("content://")

    val hasPlayableContent: Boolean
        get() = status != "draft" && (hasRealVideo || (subtitlesJson.isNotBlank() && subtitlesJson != "[]"))
}

object ChispaCdnValidator {
    private val subtitleJsonParser = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    fun isValidHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val afterScheme = trimmed.substringAfter("://")
        val host = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#")
        return host.contains('.') && host.length >= 4 && !trimmed.any { it.isWhitespace() }
    }

    fun isValidSubtitleJson(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed == "[]") return true
        return try {
            val cues = subtitleJsonParser.decodeFromString<List<SubtitleCue>>(trimmed)
            cues.all { it.endSecond >= it.startSecond && it.text.isNotBlank() }
        } catch (_: Exception) {
            false
        }
    }

    fun isReleaseWindowOpen(scheduledAt: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val trimmed = scheduledAt.trim()
        if (trimmed.isBlank()) return true
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val fmt = java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                    isLenient = false
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(trimmed) ?: continue
                return parsed.time <= nowMillis
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return true
    }
}

@Serializable
data class SubtitleCue(
    val startSecond: Int = 0,
    val endSecond: Int = 10,
    val speaker: String = "",
    val speakerColorKey: String = "narrator", // elena, mateo, valeria, hector, narrator
    val sceneLabel: String = "",
    val text: String = ""
)

@Keep
@IgnoreExtraProperties
data class WatchProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seriesId: String = "",
    val episodeId: String = "",
    val episodeNumber: Long = 1L,
    val progressSeconds: Long = 0L,
    val durationSeconds: Long = 90L,
    val completed: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserListItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seriesId: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserLikeItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seriesId: String = "",
    @ServerTimestamp val likedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserEpisodeLikeItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val episodeId: String = "",
    @ServerTimestamp val likedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMicroDramaLikeItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val microdramaId: String = "",
    @ServerTimestamp val likedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserWallet(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val coinBalance: Long = 0L,
    val checkInStreak: Long = 0L,
    val lastCheckInDate: String = "",
    val rewardedAdsWatchedDate: String = "",
    val rewardedAdsWatchedToday: Long = 0L,
    val unlockedEpisodeIds: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ChispaCoinPack(
    val itemId: String,
    val playProductId: String,
    val coins: Long,
    val title: String,
    val bonusLabel: String,
    val fallbackPriceCents: Long
)

object ChispaCoinEconomy {
    val coinPacks: List<ChispaCoinPack> = listOf(
        ChispaCoinPack(
            itemId = "coins_100",
            playProductId = "chispa_coins_100",
            coins = 100L,
            title = "100 Chispas",
            bonusLabel = "Pack Inicial",
            fallbackPriceCents = 199L
        ),
        ChispaCoinPack(
            itemId = "coins_500",
            playProductId = "chispa_coins_500",
            coins = 500L,
            title = "500 Chispas",
            bonusLabel = "+20% extra",
            fallbackPriceCents = 799L
        ),
        ChispaCoinPack(
            itemId = "coins_1200",
            playProductId = "chispa_coins_1200",
            coins = 1200L,
            title = "1.200 Chispas",
            bonusLabel = "Mejor valor",
            fallbackPriceCents = 1499L
        )
    )

    val dailyCheckInRewards: List<Long> = listOf(10L, 15L, 20L, 25L, 30L, 40L, 60L)

    fun coinsForDayStreak(dayIndex1To7: Int): Long {
        val safeIdx = (dayIndex1To7 - 1).coerceIn(0, dailyCheckInRewards.lastIndex)
        return dailyCheckInRewards[safeIdx]
    }

    fun coinsForPackItem(itemId: String): Long =
        coinPacks.firstOrNull { it.itemId == itemId || it.playProductId == itemId }?.coins ?: 100L
}

@Keep
@IgnoreExtraProperties
data class WatchHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seriesId: String = "",
    val episodeId: String = "",
    val episodeNumber: Long = 1L,
    val seriesTitle: String = "",
    val episodeTitle: String = "",
    @ServerTimestamp val watchedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plan: String = "free", // "free" | "monthly" | "annual"
    val status: String = "pending_webhook", // "pending_webhook" | "active" | "cancelled" | "expired"
    @ServerTimestamp val startDate: Timestamp? = null,
    val endDate: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountCents: Long = 0L,
    val currency: String = "EUR",
    val status: String = "pending_verification",
    val providerReference: String = "",
    val itemType: String = "subscription",
    val itemId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnalyticsEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val seriesId: String = "",
    val episodeId: String = "",
    val watchedSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonetizationConfig(
    @DocumentId val id: String = "monetization",
    val adsTestMode: Boolean = true,
    val firstInterstitialActions: Long = 5L,
    val repeatInterstitialActions: Long = 20L,
    val adOnSeriesSwitch: Boolean = true,
    val monthlyPriceCents: Long = 499L,
    val annualPriceCents: Long = 3999L,
    val singleEpisodePriceCents: Long = 99L,
    val stripeConfigured: Boolean = false,
    val rewardedAdsEnabled: Boolean = true,
    val dailyRewardedAdLimit: Long = 5L,
    val defaultEpisodeCoinCost: Long = 20L,
    val admobBannerUnitId: String = "",
    val admobInterstitialUnitId: String = "",
    val admobRewardedUnitId: String = "",
    val stripeCheckoutUrl: String = "",
    val backendVerifyUrl: String = "",
    val privacyPolicyUrl: String = "",
    val termsOfServiceUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ContinueWatchingEntry(
    val series: Series,
    val episode: Episode,
    val progress: WatchProgress
)

data class SearchResults(
    val series: List<Series> = emptyList(),
    val episodes: List<Pair<Series, Episode>> = emptyList(),
    val categories: List<String> = emptyList()
)

data class AnalyticsSummary(
    val registeredUsers: Int = 0,
    val activeUsers: Int = 0,
    val subscribersCount: Int = 0,
    val blockedUsersCount: Int = 0,
    val totalPlaybacks: Int = 0,
    val completedEpisodes: Int = 0,
    val averageWatchSeconds: Int = 0,
    val totalWatchSeconds: Long = 0L,
    val abandonCount: Int = 0,
    val premiumConversions: Int = 0,
    val conversionRatePct: Double = 0.0,
    val coinPurchasesCount: Int = 0,
    val verifiedRevenueCents: Long = 0L,
    val retentionByEpisode: Map<Long, Int> = emptyMap(),
    val popularSeriesIds: List<Pair<String, Int>> = emptyList(),
    val revenueBySeries: List<Pair<String, Long>> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class AnalyticsSummaryDoc(
    @DocumentId val id: String = "global",
    val registeredUsers: Long = 0L,
    val activeUsers: Long = 0L,
    val subscribersCount: Long = 0L,
    val blockedUsersCount: Long = 0L,
    val totalPlaybacks: Long = 0L,
    val completedEpisodes: Long = 0L,
    val averageWatchSeconds: Long = 0L,
    val totalWatchSeconds: Long = 0L,
    val abandonCount: Long = 0L,
    val premiumConversions: Long = 0L,
    val conversionRatePct: Double = 0.0,
    val coinPurchasesCount: Long = 0L,
    val verifiedRevenueCents: Long = 0L,
    val retentionByEpisode: Map<String, Long> = emptyMap(),
    val popularSeriesMap: Map<String, Long> = emptyMap(),
    val revenueBySeriesMap: Map<String, Long> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAnalyticsSummary(): AnalyticsSummary {
        val avgWatch = if (averageWatchSeconds > 0L) {
            averageWatchSeconds.toInt()
        } else if (totalPlaybacks > 0L) {
            (totalWatchSeconds / totalPlaybacks).toInt()
        } else {
            0
        }
        return AnalyticsSummary(
            registeredUsers = registeredUsers.toInt().coerceAtLeast(0),
            activeUsers = activeUsers.toInt().coerceAtLeast(0),
            subscribersCount = subscribersCount.toInt().coerceAtLeast(0),
            blockedUsersCount = blockedUsersCount.toInt().coerceAtLeast(0),
            totalPlaybacks = totalPlaybacks.toInt().coerceAtLeast(0),
            completedEpisodes = completedEpisodes.toInt().coerceAtLeast(0),
            averageWatchSeconds = avgWatch.coerceAtLeast(0),
            totalWatchSeconds = totalWatchSeconds.coerceAtLeast(0L),
            abandonCount = abandonCount.toInt().coerceAtLeast(0),
            premiumConversions = premiumConversions.toInt().coerceAtLeast(0),
            conversionRatePct = conversionRatePct.coerceIn(0.0, 100.0),
            coinPurchasesCount = coinPurchasesCount.toInt().coerceAtLeast(0),
            verifiedRevenueCents = verifiedRevenueCents.coerceAtLeast(0L),
            retentionByEpisode = retentionByEpisode
                .mapNotNull { (k, v) -> k.toLongOrNull()?.let { it to v.toInt() } }
                .toMap()
                .toSortedMap(),
            popularSeriesIds = popularSeriesMap
                .map { (k, v) -> k to v.toInt() }
                .sortedByDescending { it.second },
            revenueBySeries = revenueBySeriesMap
                .map { (k, v) -> k to v }
                .sortedByDescending { it.second }
        )
    }
}

val CHISPA_CATALOG_GENRES: List<String> = listOf(
    "Romance",
    "Drama",
    "Traición",
    "Venganza",
    "Millonarios",
    "Mafia",
    "Suspense",
    "Fantasía",
    "Ciencia ficción",
    "Terror",
    "Acción",
    "Historias familiares"
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetType: String = "series", // "series" | "episode" | "microdrama"
    val targetId: String = "",
    val targetTitle: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open", // "open" | "resolved" | "dismissed" | "hidden"
    val resolutionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)


