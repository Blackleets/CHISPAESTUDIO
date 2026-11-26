package com.example.data

import com.example.model.MonetizationConfig

/**
 * Supported ad formats for CHISPA's ad-ready architecture.
 */
enum class AdFormat(val label: String) {
    BANNER("Banner"),
    INTERSTITIAL("Intersticial"),
    REWARDED_PREVIEW("Vista previa bonificada")
}

/**
 * Canonical ad placements with standard Google Test Ad Unit IDs (safe for development/testing).
 * Swap [TestModeAdProvider] for a production AdMob / IMA SDK adapter when publishing.
 */
enum class AdPlacement(
    val placementId: String,
    val format: AdFormat,
    val testAdUnitId: String,
    val description: String
) {
    BANNER_POPULAR(
        placementId = "chispa_banner_popular",
        format = AdFormat.BANNER,
        testAdUnitId = "ca-app-pub-3940256099942544/6300978111",
        description = "Banner en catálogo Ranking Popular"
    ),
    BANNER_NOVEDADES(
        placementId = "chispa_banner_novedades",
        format = AdFormat.BANNER,
        testAdUnitId = "ca-app-pub-3940256099942544/6300978111",
        description = "Banner en sección Novedades"
    ),
    BANNER_SERIES_DETAIL(
        placementId = "chispa_banner_series_detail",
        format = AdFormat.BANNER,
        testAdUnitId = "ca-app-pub-3940256099942544/6300978111",
        description = "Banner al pie de ficha de serie"
    ),
    BANNER_MYSPACE(
        placementId = "chispa_banner_myspace",
        format = AdFormat.BANNER,
        testAdUnitId = "ca-app-pub-3940256099942544/6300978111",
        description = "Banner en Mi Espacio"
    ),
    INTERSTITIAL_NAV(
        placementId = "chispa_interstitial_nav",
        format = AdFormat.INTERSTITIAL,
        testAdUnitId = "ca-app-pub-3940256099942544/1033173712",
        description = "Intersticial por umbral configurable de acciones"
    ),
    INTERSTITIAL_SERIES_SWITCH(
        placementId = "chispa_interstitial_series_switch",
        format = AdFormat.INTERSTITIAL,
        testAdUnitId = "ca-app-pub-3940256099942544/1033173712",
        description = "Intersticial al cambiar de serie fuera de reproducción"
    ),
    REWARDED_PREVIEW(
        placementId = "chispa_rewarded_preview",
        format = AdFormat.REWARDED_PREVIEW,
        testAdUnitId = "ca-app-pub-3940256099942544/5224354917",
        description = "Desbloqueo temporal de prueba para episodios Premium"
    );

    companion object {
        fun fromPlacementId(id: String): AdPlacement? =
            entries.firstOrNull { it.placementId == id }

        fun resolveBannerUnitId(placementId: String, config: MonetizationConfig): String {
            val fallback = fromPlacementId(placementId)?.testAdUnitId ?: BANNER_POPULAR.testAdUnitId
            return if (!config.adsTestMode && config.admobBannerUnitId.isNotBlank()) {
                config.admobBannerUnitId.trim()
            } else {
                fallback
            }
        }

        fun resolveInterstitialUnitId(placementId: String, config: MonetizationConfig): String {
            val fallback = fromPlacementId(placementId)?.testAdUnitId ?: INTERSTITIAL_NAV.testAdUnitId
            return if (!config.adsTestMode && config.admobInterstitialUnitId.isNotBlank()) {
                config.admobInterstitialUnitId.trim()
            } else {
                fallback
            }
        }

        fun resolveRewardedUnitId(config: MonetizationConfig): String {
            return if (!config.adsTestMode && config.admobRewardedUnitId.isNotBlank()) {
                config.admobRewardedUnitId.trim()
            } else {
                REWARDED_PREVIEW.testAdUnitId
            }
        }
    }
}

/**
 * Abstraction ready for real ad platform integration (Google AdMob + UMP SDK).
 */
interface ChispaAdProvider {
    val providerName: String
    val isTestMode: Boolean
    fun buildBannerPayload(placementId: String, config: MonetizationConfig): AdBannerPayload
    fun buildInterstitialPayload(
        id: String,
        title: String,
        message: String,
        triggerReason: String,
        config: MonetizationConfig,
        placementId: String = AdPlacement.INTERSTITIAL_NAV.placementId
    ): AdDisplayRequest
    fun recordTestImpression(
        adId: String,
        placementId: String,
        format: AdFormat = AdPlacement.fromPlacementId(placementId)?.format ?: AdFormat.INTERSTITIAL
    )
}

data class AdBannerPayload(
    val placementId: String,
    val adUnitId: String = AdPlacement.fromPlacementId(placementId)?.testAdUnitId
        ?: AdPlacement.BANNER_POPULAR.testAdUnitId,
    val providerName: String,
    val badgeLabel: String,
    val headline: String,
    val body: String,
    val isTestMode: Boolean
)

data class AdDisplayRequest(
    val id: String,
    val placementId: String,
    val adUnitId: String = AdPlacement.fromPlacementId(placementId)?.testAdUnitId
        ?: AdPlacement.INTERSTITIAL_NAV.testAdUnitId,
    val format: AdFormat = AdFormat.INTERSTITIAL,
    val providerName: String,
    val title: String,
    val message: String,
    val isTestMode: Boolean,
    val triggerReason: String
)

data class AdTestMetrics(
    val countableActions: Int = 0,
    val actionsUntilNextInterstitial: Int = 5,
    val bannerImpressions: Int = 0,
    val interstitialImpressions: Int = 0,
    val rewardedPreviewImpressions: Int = 0,
    val isPlaybackLocked: Boolean = false,
    val personalizedAdsAllowed: Boolean = false
) {
    val totalImpressions: Int
        get() = bannerImpressions + interstitialImpressions + rewardedPreviewImpressions
}

class TestModeAdProvider : ChispaAdProvider {
    override val providerName: String = "CHISPA Ad Adapter (AdMob + UMP Ready)"
    override val isTestMode: Boolean = true

    private data class RecordedImpression(
        val adId: String,
        val placementId: String,
        val format: AdFormat
    )

    private val recordedImpressions = mutableListOf<RecordedImpression>()
    private val seenImpressionKeys = mutableSetOf<String>()

    override fun buildBannerPayload(placementId: String, config: MonetizationConfig): AdBannerPayload {
        val placement = AdPlacement.fromPlacementId(placementId)
        val unitId = AdPlacement.resolveBannerUnitId(placementId, config)
        val effectiveTestMode = config.adsTestMode || unitId == (placement?.testAdUnitId ?: AdPlacement.BANNER_POPULAR.testAdUnitId)
        return AdBannerPayload(
            placementId = placementId,
            adUnitId = unitId,
            providerName = if (effectiveTestMode) providerName else "Google AdMob Producción",
            badgeLabel = if (effectiveTestMode) "ANUNCIO DE PRUEBA · SIN INGRESOS" else "PUBLICIDAD",
            headline = if (effectiveTestMode) "Banner de prueba · ${placement?.description ?: placementId}" else "Espacio patrocinado CHISPA",
            body = if (effectiveTestMode) {
                "Contenido publicitario de prueba. Desactiva Modo Prueba e introduce tus Unit IDs de AdMob para monetizar."
            } else {
                "Publicidad servida mediante Google AdMob."
            },
            isTestMode = effectiveTestMode
        )
    }

    override fun buildInterstitialPayload(
        id: String,
        title: String,
        message: String,
        triggerReason: String,
        config: MonetizationConfig,
        placementId: String
    ): AdDisplayRequest {
        val placement = AdPlacement.fromPlacementId(placementId) ?: AdPlacement.INTERSTITIAL_NAV
        val unitId = AdPlacement.resolveInterstitialUnitId(placement.placementId, config)
        val effectiveTestMode = config.adsTestMode || unitId == placement.testAdUnitId
        return AdDisplayRequest(
            id = id,
            placementId = placement.placementId,
            adUnitId = unitId,
            format = AdFormat.INTERSTITIAL,
            providerName = if (effectiveTestMode) providerName else "Google AdMob Producción",
            title = title,
            message = message,
            isTestMode = effectiveTestMode,
            triggerReason = triggerReason
        )
    }

    override fun recordTestImpression(adId: String, placementId: String, format: AdFormat) {
        val key = "$format:$placementId:$adId"
        if (seenImpressionKeys.add(key)) {
            recordedImpressions.add(RecordedImpression(adId, placementId, format))
        }
    }

    fun getTestImpressionCount(): Int = recordedImpressions.size

    fun getImpressionCountByFormat(format: AdFormat): Int =
        recordedImpressions.count { it.format == format }
}

/**
 * Configurable Ad Engine for CHISPA.
 * - First interstitial after [MonetizationConfig.firstInterstitialActions] countable actions (default 5).
 * - Subsequent interstitials every [MonetizationConfig.repeatInterstitialActions] countable actions (default 20).
 * - Optional interstitial when switching series outside active video playback.
 * - NEVER counts search keystrokes.
 * - NEVER shows two ads for the same action.
 * - NEVER interrupts active episode playback or the 3-second autoplay countdown.
 */
class AdEngine(
    initialActionCount: Int = 0,
    val provider: ChispaAdProvider = TestModeAdProvider()
) {
    var countableActions: Int = initialActionCount
        private set

    var isPlaybackOrCountdownActive: Boolean = false
        private set

    var personalizedAdsAllowed: Boolean = false
        private set

    private var lastShownActionCount: Int = -1
    private var lastSeriesId: String? = null
    private var bannerImpressionSessionIndex: Int = 0

    fun setPlaybackOrCountdownActive(active: Boolean) {
        isPlaybackOrCountdownActive = active
    }

    fun setPersonalizedAdsAllowed(allowed: Boolean) {
        personalizedAdsAllowed = allowed
    }

    fun syncActionCount(count: Int) {
        if (count > countableActions) {
            countableActions = count
        }
    }

    fun canShowBanner(isUserPremium: Boolean): Boolean {
        return !isUserPremium && !isPlaybackOrCountdownActive
    }

    fun getBannerForPlacement(placementId: String, config: MonetizationConfig): AdBannerPayload {
        return provider.buildBannerPayload(placementId, config)
    }

    fun recordBannerDisplayed(
        placementId: String,
        isUserPremium: Boolean
    ) {
        if (!canShowBanner(isUserPremium)) return
        bannerImpressionSessionIndex += 1
        provider.recordTestImpression(
            adId = "banner_${placementId}_$bannerImpressionSessionIndex",
            placementId = placementId,
            format = AdFormat.BANNER
        )
    }

    fun recordRewardedPreviewUnlocked(episodeId: String) {
        provider.recordTestImpression(
            adId = "rewarded_$episodeId",
            placementId = AdPlacement.REWARDED_PREVIEW.placementId,
            format = AdFormat.REWARDED_PREVIEW
        )
    }

    fun actionsUntilNextInterstitial(config: MonetizationConfig): Int {
        val first = config.firstInterstitialActions.toInt().coerceAtLeast(1)
        val repeat = config.repeatInterstitialActions.toInt().coerceAtLeast(1)
        return if (countableActions < first) {
            first - countableActions
        } else {
            val remainder = (countableActions - first) % repeat
            repeat - remainder
        }
    }

    fun getMetrics(config: MonetizationConfig): AdTestMetrics {
        val testProvider = provider as? TestModeAdProvider
        return AdTestMetrics(
            countableActions = countableActions,
            actionsUntilNextInterstitial = actionsUntilNextInterstitial(config),
            bannerImpressions = testProvider?.getImpressionCountByFormat(AdFormat.BANNER) ?: 0,
            interstitialImpressions = testProvider?.getImpressionCountByFormat(AdFormat.INTERSTITIAL) ?: 0,
            rewardedPreviewImpressions = testProvider?.getImpressionCountByFormat(AdFormat.REWARDED_PREVIEW) ?: 0,
            isPlaybackLocked = isPlaybackOrCountdownActive,
            personalizedAdsAllowed = personalizedAdsAllowed
        )
    }

    /**
     * Registers a single countable user action (e.g. opening a series, switching tab, toggling list).
     * Never call on search typing!
     * Returns an [AdDisplayRequest] only if cadence triggers AND playback/countdown is inactive.
     */
    fun registerCountableAction(
        actionId: String,
        config: MonetizationConfig,
        isUserPremium: Boolean
    ): AdDisplayRequest? {
        if (isUserPremium) return null
        countableActions += 1

        if (isPlaybackOrCountdownActive) return null
        if (lastShownActionCount == countableActions) return null

        val first = config.firstInterstitialActions.toInt().coerceAtLeast(1)
        val repeat = config.repeatInterstitialActions.toInt().coerceAtLeast(1)

        val shouldShow = if (countableActions == first) {
            true
        } else if (countableActions > first) {
            (countableActions - first) % repeat == 0
        } else {
            false
        }

        if (!shouldShow) return null

        lastShownActionCount = countableActions
        val adId = "ad_${actionId}_$countableActions"
        provider.recordTestImpression(
            adId = adId,
            placementId = AdPlacement.INTERSTITIAL_NAV.placementId,
            format = AdFormat.INTERSTITIAL
        )
        return provider.buildInterstitialPayload(
            id = adId,
            title = "Espacio patrocinado de prueba",
            message = "CHISPA financia episodios gratuitos con publicidad responsable. Este intersticial está en Modo de Prueba (contenido simulado, sin ingresos reales) y nunca interrumpe la reproducción.",
            triggerReason = "Acción #$countableActions",
            config = config,
            placementId = AdPlacement.INTERSTITIAL_NAV.placementId
        )
    }

    /**
     * Evaluates series switch ad rule when opening a different series outside active playback/countdown.
     */
    fun onSeriesSelected(
        seriesId: String,
        config: MonetizationConfig,
        isUserPremium: Boolean
    ): AdDisplayRequest? {
        val previous = lastSeriesId
        lastSeriesId = seriesId
        if (isUserPremium) return null
        if (!config.adOnSeriesSwitch) return null
        if (previous == null || previous == seriesId) return null
        if (isPlaybackOrCountdownActive) return null

        val adId = "ad_switch_${seriesId}_${System.currentTimeMillis()}"
        provider.recordTestImpression(
            adId = adId,
            placementId = AdPlacement.INTERSTITIAL_SERIES_SWITCH.placementId,
            format = AdFormat.INTERSTITIAL
        )
        return provider.buildInterstitialPayload(
            id = adId,
            title = "Cambio de serie · Anuncio de prueba",
            message = "Transición entre series fuera de reproducción. Contenido de prueba activo: estructura preparada para SDK publicitario real (AdMob / IMA).",
            triggerReason = "Cambio de serie",
            config = config,
            placementId = AdPlacement.INTERSTITIAL_SERIES_SWITCH.placementId
        )
    }
}
