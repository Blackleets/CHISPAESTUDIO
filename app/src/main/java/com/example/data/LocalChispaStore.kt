package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class LocalWatchProgress(
    val seriesId: String,
    val episodeId: String,
    val episodeNumber: Long,
    val progressSeconds: Long,
    val durationSeconds: Long,
    val completed: Boolean,
    val updatedAtMillis: Long
)

@Serializable
data class LocalWatchHistory(
    val seriesId: String,
    val episodeId: String,
    val episodeNumber: Long,
    val seriesTitle: String,
    val episodeTitle: String,
    val watchedAtMillis: Long
)

@Serializable
data class LocalChispaSnapshot(
    val myListSeriesIds: List<String> = emptyList(),
    val watchProgress: Map<String, LocalWatchProgress> = emptyMap(),
    val watchHistory: List<LocalWatchHistory> = emptyList(),
    val adActionCount: Int = 0,
    val gdprConsent: Boolean = false,
    val analyticsOptIn: Boolean = false,
    val unlockedEpisodeIds: List<String> = emptyList(),
    val likedSeriesIds: List<String> = emptyList(),
    val coinBalance: Long = 0L,
    val checkInStreak: Int = 0,
    val lastCheckInDate: String = "",
    val rewardedAdsWatchedDate: String = "",
    val rewardedAdsWatchedToday: Int = 0,
    val unlockedWithCoinsEpisodeIds: List<String> = emptyList(),
    val pendingEpisodePurchaseId: String? = null,
    val notificationsEnabled: Boolean = false
)

/**
 * Persistent local storage preserving backward compatibility with key `chispa_v1`.
 * Never erases existing user data during upgrades or cloud sign-in migrations.
 */
class LocalChispaStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadSnapshot(): LocalChispaSnapshot {
        val raw = prefs.getString(KEY_STATE_V1, null) ?: return LocalChispaSnapshot()
        return try {
            json.decodeFromString<LocalChispaSnapshot>(raw)
        } catch (_: Exception) {
            LocalChispaSnapshot()
        }
    }

    private fun saveSnapshot(snapshot: LocalChispaSnapshot) {
        prefs.edit().putString(KEY_STATE_V1, json.encodeToString(snapshot)).apply()
    }

    fun toggleMyList(seriesId: String): LocalChispaSnapshot {
        val current = loadSnapshot()
        val updated = if (seriesId in current.myListSeriesIds) {
            current.myListSeriesIds - seriesId
        } else {
            current.myListSeriesIds + seriesId
        }
        return current.copy(myListSeriesIds = updated).also(::saveSnapshot)
    }

    fun toggleLikeSeries(seriesId: String): LocalChispaSnapshot {
        val current = loadSnapshot()
        val updated = if (seriesId in current.likedSeriesIds) {
            current.likedSeriesIds - seriesId
        } else {
            current.likedSeriesIds + seriesId
        }
        return current.copy(likedSeriesIds = updated).also(::saveSnapshot)
    }

    fun saveProgress(
        seriesId: String,
        episodeId: String,
        episodeNumber: Long,
        progressSeconds: Long,
        durationSeconds: Long,
        completed: Boolean
    ): LocalChispaSnapshot {
        val current = loadSnapshot()
        val existing = current.watchProgress[episodeId]
        val finalCompleted = completed || (existing?.completed == true)
        val updatedMap = current.watchProgress.toMutableMap()
        updatedMap[episodeId] = LocalWatchProgress(
            seriesId = seriesId,
            episodeId = episodeId,
            episodeNumber = episodeNumber,
            progressSeconds = progressSeconds,
            durationSeconds = durationSeconds,
            completed = finalCompleted,
            updatedAtMillis = System.currentTimeMillis()
        )
        return current.copy(watchProgress = updatedMap).also(::saveSnapshot)
    }

    fun recordHistory(
        seriesId: String,
        episodeId: String,
        episodeNumber: Long,
        seriesTitle: String,
        episodeTitle: String
    ): LocalChispaSnapshot {
        val current = loadSnapshot()
        val filtered = current.watchHistory.filterNot { it.episodeId == episodeId }
        val entry = LocalWatchHistory(
            seriesId = seriesId,
            episodeId = episodeId,
            episodeNumber = episodeNumber,
            seriesTitle = seriesTitle,
            episodeTitle = episodeTitle,
            watchedAtMillis = System.currentTimeMillis()
        )
        val updated = (listOf(entry) + filtered).take(50)
        return current.copy(watchHistory = updated).also(::saveSnapshot)
    }

    fun saveAdActionCount(count: Int): LocalChispaSnapshot {
        val current = loadSnapshot()
        return current.copy(adActionCount = count).also(::saveSnapshot)
    }

    fun saveConsent(gdprConsent: Boolean, analyticsOptIn: Boolean): LocalChispaSnapshot {
        val current = loadSnapshot()
        return current.copy(
            gdprConsent = gdprConsent,
            analyticsOptIn = analyticsOptIn
        ).also(::saveSnapshot)
    }

    fun saveNotificationsEnabled(enabled: Boolean): LocalChispaSnapshot {
        val current = loadSnapshot()
        return current.copy(notificationsEnabled = enabled).also(::saveSnapshot)
    }

    fun unlockEpisodeWithTestAd(episodeId: String, todayDate: String = currentUtcDate()): LocalChispaSnapshot {
        val current = loadSnapshot()
        val updated = (current.unlockedEpisodeIds + episodeId).distinct()
        val watchedToday = if (current.rewardedAdsWatchedDate == todayDate) {
            current.rewardedAdsWatchedToday + 1
        } else {
            1
        }
        return current.copy(
            unlockedEpisodeIds = updated,
            rewardedAdsWatchedDate = todayDate,
            rewardedAdsWatchedToday = watchedToday
        ).also(::saveSnapshot)
    }

    fun rewardedAdsWatchedCount(todayDate: String = currentUtcDate()): Int {
        val current = loadSnapshot()
        return if (current.rewardedAdsWatchedDate == todayDate) current.rewardedAdsWatchedToday else 0
    }

    fun claimDailyCheckIn(
        todayDate: String = currentUtcDate(),
        yesterdayDate: String = previousUtcDate()
    ): Pair<LocalChispaSnapshot, Long> {
        val current = loadSnapshot()
        if (current.lastCheckInDate == todayDate) {
            return current to 0L
        }
        val nextStreak = if (current.lastCheckInDate == yesterdayDate) {
            (current.checkInStreak % 7) + 1
        } else {
            1
        }
        val rewardCoins = com.example.model.ChispaCoinEconomy.coinsForDayStreak(nextStreak)
        val updated = current.copy(
            coinBalance = current.coinBalance + rewardCoins,
            checkInStreak = nextStreak,
            lastCheckInDate = todayDate
        ).also(::saveSnapshot)
        return updated to rewardCoins
    }

    fun spendCoinsToUnlockEpisode(episodeId: String, cost: Long): Pair<LocalChispaSnapshot, Boolean> {
        val safeCost = cost.coerceAtLeast(1L)
        val current = loadSnapshot()
        if (episodeId in current.unlockedWithCoinsEpisodeIds) {
            return current to true
        }
        if (current.coinBalance < safeCost) {
            return current to false
        }
        val updated = current.copy(
            coinBalance = current.coinBalance - safeCost,
            unlockedWithCoinsEpisodeIds = (current.unlockedWithCoinsEpisodeIds + episodeId).distinct()
        ).also(::saveSnapshot)
        return updated to true
    }

    fun creditCoins(amount: Long): LocalChispaSnapshot {
        val safeAmount = amount.coerceAtLeast(0L)
        val current = loadSnapshot()
        return current.copy(coinBalance = current.coinBalance + safeAmount).also(::saveSnapshot)
    }

    fun setPendingEpisodePurchase(episodeId: String?): LocalChispaSnapshot {
        val current = loadSnapshot()
        return current.copy(
            pendingEpisodePurchaseId = episodeId?.trim()?.takeIf { it.isNotBlank() }
        ).also(::saveSnapshot)
    }

    fun markEpisodePurchased(episodeId: String): LocalChispaSnapshot {
        val cleanId = episodeId.trim()
        val current = loadSnapshot()
        val updatedUnlocked = if (cleanId.isNotBlank()) {
            (current.unlockedEpisodeIds + cleanId).distinct()
        } else {
            current.unlockedEpisodeIds
        }
        return current.copy(
            unlockedEpisodeIds = updatedUnlocked,
            pendingEpisodePurchaseId = null
        ).also(::saveSnapshot)
    }

    fun clearAllLocalData(): LocalChispaSnapshot {
        val empty = LocalChispaSnapshot()
        prefs.edit().clear().apply()
        return empty
    }

    companion object {
        const val PREFS_NAME = "chispa_v1"
        private const val KEY_STATE_V1 = "chispa_v1_payload"

        fun currentUtcDate(nowMillis: Long = System.currentTimeMillis()): String {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = nowMillis
            }
            return "%04d-%02d-%02d".format(
                java.util.Locale.US,
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.DAY_OF_MONTH)
            )
        }

        fun previousUtcDate(nowMillis: Long = System.currentTimeMillis()): String =
            currentUtcDate(nowMillis - 86_400_000L)
    }
}
