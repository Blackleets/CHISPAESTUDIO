package com.example.data

import java.net.URI

sealed interface ChispaDeepLinkTarget {
    data class Series(val seriesId: String) : ChispaDeepLinkTarget
    data class Episode(val seriesId: String, val episodeNumber: Long) : ChispaDeepLinkTarget
    data class MicroDrama(val microDramaId: String) : ChispaDeepLinkTarget
    data object CheckIn : ChispaDeepLinkTarget
    data object MyList : ChispaDeepLinkTarget
}

/**
 * Pure Kotlin parser & canonical URL builder for CHISPA App Links (`https://chispa.tv/...`)
 * and custom-scheme links (`chispa://...`). Safe to run on both JVM unit tests and Android.
 */
object ChispaDeepLinkParser {
    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    private val ALLOWED_HTTPS_HOSTS = setOf("chispa.tv", "www.chispa.tv")

    fun parse(rawUrl: String?): ChispaDeepLinkTarget? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 512 } ?: return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val pathSegments = (uri.path ?: "")
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val queryEp = parseEpisodeQuery(uri.query)

        return when (scheme) {
            "https" -> {
                if (host !in ALLOWED_HTTPS_HOSTS) return null
                parseSegments(pathSegments, queryEp)
            }
            "chispa" -> {
                val combined = listOf(host) + pathSegments
                parseSegments(combined, queryEp)
            }
            else -> null
        }
    }

    private fun parseSegments(segments: List<String>, queryEp: Long?): ChispaDeepLinkTarget? {
        if (segments.isEmpty()) return null
        return when (segments[0].lowercase()) {
            "series" -> {
                val seriesId = segments.getOrNull(1)?.takeIf { VALID_ID_REGEX.matches(it) } ?: return null
                val epFromPath = if (segments.size >= 4 && segments[2].equals("ep", ignoreCase = true)) {
                    segments[3].toLongOrNull()?.takeIf { it in 1L..500L } ?: return null
                } else {
                    null
                }
                val epNumber = epFromPath ?: queryEp
                if (epNumber != null) {
                    ChispaDeepLinkTarget.Episode(seriesId = seriesId, episodeNumber = epNumber)
                } else {
                    ChispaDeepLinkTarget.Series(seriesId = seriesId)
                }
            }
            "microdrama" -> {
                val microDramaId = segments.getOrNull(1)?.takeIf { VALID_ID_REGEX.matches(it) } ?: return null
                ChispaDeepLinkTarget.MicroDrama(microDramaId = microDramaId)
            }
            "checkin" -> ChispaDeepLinkTarget.CheckIn
            "mylist" -> ChispaDeepLinkTarget.MyList
            else -> null
        }
    }

    private fun parseEpisodeQuery(rawQuery: String?): Long? {
        if (rawQuery.isNullOrBlank()) return null
        return rawQuery.split('&')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
            }
            .firstOrNull { (k, _) -> k.equals("ep", ignoreCase = true) || k.equals("episode", ignoreCase = true) }
            ?.second
            ?.toLongOrNull()
            ?.takeIf { it in 1L..500L }
    }

    fun buildSeriesShareUrl(seriesId: String): String {
        val cleanId = sanitizeSegment(seriesId)
        return "https://chispa.tv/series/$cleanId"
    }

    fun buildEpisodeShareUrl(seriesId: String, episodeNumber: Long): String {
        val cleanId = sanitizeSegment(seriesId)
        val safeEp = episodeNumber.coerceIn(1L, 500L)
        return "https://chispa.tv/series/$cleanId/ep/$safeEp"
    }

    fun buildMicroDramaShareUrl(microDramaId: String): String {
        val cleanId = sanitizeSegment(microDramaId)
        return "https://chispa.tv/microdrama/$cleanId"
    }

    private fun sanitizeSegment(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "featured" }
}
