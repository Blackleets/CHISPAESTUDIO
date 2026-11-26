package com.example.data

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.model.ChispaCdnValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.Collections

/**
 * Shared 256 MB LRU disk cache + low-latency ExoPlayer builder + next-clip head prefetching
 * for CHISPA's 9:16 vertical microdrama feeds.
 */
@OptIn(UnstableApi::class)
object ChispaMediaCache {
    private const val MAX_CACHE_BYTES = 256L * 1024L * 1024L // 256 MB LRU disk cache
    private const val DEFAULT_PREFETCH_BYTES = 1_500_000L // ~1.5 MB head buffer for instant swipe-next
    private const val PREFETCH_HISTORY_LIMIT = 40

    private val cacheLock = Any()
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchedUrls: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    @Volatile
    private var simpleCache: SimpleCache? = null

    fun getOrCreateCache(context: Context): SimpleCache? {
        simpleCache?.let { return it }
        synchronized(cacheLock) {
            simpleCache?.let { return it }
            val appCtx = context.applicationContext
            val created = runCatching {
                val cacheDir = File(appCtx.cacheDir, "chispa_media_cache")
                if (!cacheDir.exists()) {
                    cacheDir.mkdirs()
                }
                val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
                val dbProvider = StandaloneDatabaseProvider(appCtx)
                SimpleCache(cacheDir, evictor, dbProvider)
            }.onFailure { err ->
                ChispaTelemetry.recordNonFatal("media_cache", "Unable to initialize SimpleCache", err)
            }.getOrNull()
            simpleCache = created
            return created
        }
    }

    fun buildDataSourceFactory(context: Context): DataSource.Factory {
        val appCtx = context.applicationContext
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(10_000)
            .setAllowCrossProtocolRedirects(false)
        val upstreamFactory = DefaultDataSource.Factory(appCtx, httpFactory)
        val cache = getOrCreateCache(appCtx) ?: return upstreamFactory
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun buildLoadControl(): DefaultLoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                1_500, // minBufferMs: low startup latency
                15_000, // maxBufferMs: bounded memory for vertical pager
                500, // bufferForPlaybackMs: fast start
                1_000 // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

    fun buildExoPlayer(
        context: Context,
        trackSelector: DefaultTrackSelector? = null
    ): ExoPlayer {
        val appCtx = context.applicationContext
        val dataSourceFactory = buildDataSourceFactory(appCtx)
        val builder = ExoPlayer.Builder(appCtx)
            .setLoadControl(buildLoadControl())
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        if (trackSelector != null) {
            builder.setTrackSelector(trackSelector)
        }
        return builder.build()
    }

    fun prefetchVideoClip(
        context: Context,
        videoUrl: String?,
        maxBytes: Long = DEFAULT_PREFETCH_BYTES
    ) {
        val cleanUrl = videoUrl?.trim().orEmpty()
        if (!ChispaCdnValidator.isValidHttpsUrl(cleanUrl)) return
        // HLS playlists (.m3u8) are manifest-driven; warm up direct MP4 clips via bounded byte range
        if (cleanUrl.contains(".m3u8", ignoreCase = true)) return

        synchronized(prefetchedUrls) {
            if (cleanUrl in prefetchedUrls) return
            if (prefetchedUrls.size >= PREFETCH_HISTORY_LIMIT) {
                prefetchedUrls.clear()
            }
            prefetchedUrls.add(cleanUrl)
        }

        val appCtx = context.applicationContext
        prefetchScope.launch {
            runCatching {
                val dataSourceFactory = buildDataSourceFactory(appCtx)
                val dataSource = dataSourceFactory.createDataSource()
                val cacheDataSource = dataSource as? CacheDataSource ?: return@runCatching
                val dataSpec = DataSpec.Builder()
                    .setUri(Uri.parse(cleanUrl))
                    .setPosition(0L)
                    .setLength(maxBytes.coerceIn(128_000L, 4_000_000L))
                    .build()
                val writer = CacheWriter(cacheDataSource, dataSpec, null, null)
                writer.cache()
            }.onFailure { err ->
                prefetchedUrls.remove(cleanUrl)
                ChispaTelemetry.recordNonFatal("media_prefetch", "Clip prefetch skipped for $cleanUrl", err)
            }
        }
    }

    fun mediaItemFromUrl(videoUrl: String): MediaItem = MediaItem.fromUri(Uri.parse(videoUrl))
}
