package com.example

import com.example.data.AdEngine
import com.example.data.AdFormat
import com.example.data.AdPlacement
import com.example.data.ChispaCatalogSeed
import com.example.data.ChispaPlayProducts
import com.example.data.TestModeAdProvider
import com.example.model.ChispaCdnValidator
import com.example.model.Episode
import com.example.model.MonetizationConfig
import com.example.viewmodel.ChispaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChispaEngineUnitTest {

    @Test
    fun `catalog seed keeps 10 episodes for flagship series and marks upcoming series non-playable`() {
        val flagship = ChispaCatalogSeed.defaultSeries.first { it.id == ChispaCatalogSeed.SERIES_CENIZAS_ID }
        val marido = ChispaCatalogSeed.defaultSeries.first { it.id == ChispaCatalogSeed.SERIES_MARIDO_ID }
        val nuera = ChispaCatalogSeed.defaultSeries.first { it.id == ChispaCatalogSeed.SERIES_NUERA_ID }

        assertTrue(flagship.isPlayable)
        assertEquals(10, ChispaCatalogSeed.defaultEpisodes.count { it.seriesId == flagship.id })
        assertFalse(marido.isPlayable)
        assertFalse(nuera.isPlayable)
        assertEquals(0, ChispaCatalogSeed.defaultEpisodes.count { it.seriesId == marido.id })
        assertEquals(0, ChispaCatalogSeed.defaultEpisodes.count { it.seriesId == nuera.id })
    }

    @Test
    fun `episode 9 is unlocked by default while episode 10 is premium`() {
        val ep9 = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 9L }
        val ep10 = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 10L }
        assertFalse(ep9.premium)
        assertTrue(ep10.premium)
    }

    @Test
    fun `episode hasPlayableContent clearly distinguishes draft empty pending-video and real CDN video`() {
        val emptyPending = Episode(
            id = "ep_empty",
            seriesId = "s1",
            episodeNumber = 1L,
            title = "Vacío",
            videoUrl = "",
            subtitlesJson = "[]",
            status = "pending_video"
        )
        assertFalse(emptyPending.hasRealVideo)
        assertFalse(emptyPending.hasPlayableContent)

        val draftWithSubs = Episode(
            id = "ep_draft",
            seriesId = "s1",
            episodeNumber = 2L,
            title = "Borrador",
            videoUrl = "https://cdn.example.com/ep2.mp4",
            subtitlesJson = "[{\"startSecond\":0,\"endSecond\":5,\"speaker\":\"Elena\",\"text\":\"Hola\"}]",
            status = "draft"
        )
        assertTrue(draftWithSubs.hasRealVideo)
        assertFalse(draftWithSubs.hasPlayableContent)

        val scenesOnly = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 1L }
        assertFalse(scenesOnly.hasRealVideo)
        assertTrue(scenesOnly.hasPlayableContent)

        val realVideoEp = scenesOnly.copy(
            videoUrl = "https://cdn.chispa.example/cenizas_01.m3u8",
            status = "published"
        )
        assertTrue(realVideoEp.hasRealVideo)
        assertTrue(realVideoEp.hasPlayableContent)
    }

    @Test
    fun `ad engine triggers at action 5 then every 20 actions and never interrupts playback`() {
        val provider = TestModeAdProvider()
        val engine = AdEngine(provider = provider)
        val config = MonetizationConfig(
            adsTestMode = true,
            firstInterstitialActions = 5L,
            repeatInterstitialActions = 20L,
            adOnSeriesSwitch = true
        )

        for (i in 1..4) {
            assertNull("Action $i should not show ad", engine.registerCountableAction("a_$i", config, isUserPremium = false))
        }
        val adAt5 = engine.registerCountableAction("a_5", config, isUserPremium = false)
        assertNotNull("Action 5 must show first interstitial", adAt5)
        assertTrue(adAt5!!.isTestMode)
        assertEquals(1, provider.getTestImpressionCount())

        for (i in 6..24) {
            assertNull("Action $i should not show ad", engine.registerCountableAction("a_$i", config, isUserPremium = false))
        }
        val adAt25 = engine.registerCountableAction("a_25", config, isUserPremium = false)
        assertNotNull("Action 25 (5 + 20) must show next interstitial", adAt25)
        assertEquals(2, provider.getTestImpressionCount())

        // Lock during playback / countdown
        engine.setPlaybackOrCountdownActive(true)
        for (i in 26..45) {
            assertNull("Ads must never interrupt playback or countdown", engine.registerCountableAction("a_$i", config, isUserPremium = false))
        }
    }

    @Test
    fun `ad engine builds clearly marked test banners and respects series switch and premium users`() {
        val provider = TestModeAdProvider()
        val engine = AdEngine(provider = provider)
        val config = MonetizationConfig(adsTestMode = true, adOnSeriesSwitch = true)

        val banner = engine.getBannerForPlacement("chispa_banner_popular", config)
        assertTrue(banner.isTestMode)
        assertTrue(banner.badgeLabel.contains("PRUEBA", ignoreCase = true))
        assertEquals("chispa_banner_popular", banner.placementId)

        // First series open does not count as switch
        assertNull(engine.onSeriesSelected("series_a", config, isUserPremium = false))
        // Opening different series triggers switch ad when enabled and outside playback
        val switchAd = engine.onSeriesSelected("series_b", config, isUserPremium = false)
        assertNotNull(switchAd)
        assertTrue(switchAd!!.isTestMode)

        // Premium users never receive interstitials
        assertNull(engine.onSeriesSelected("series_c", config, isUserPremium = true))
        assertNull(engine.registerCountableAction("premium_act", config, isUserPremium = true))
    }

    @Test
    fun `search finds real series, episodes, and categories without fake results`() {
        val byEpisode = ChispaViewModel.computeSearchResults(
            query = "Episodio 9",
            seriesList = ChispaCatalogSeed.defaultSeries,
            episodeList = ChispaCatalogSeed.defaultEpisodes
        )
        assertTrue(byEpisode.episodes.any { it.second.episodeNumber == 9L })

        val byCategory = ChispaViewModel.computeSearchResults(
            query = "Venganza",
            seriesList = ChispaCatalogSeed.defaultSeries,
            episodeList = ChispaCatalogSeed.defaultEpisodes
        )
        assertTrue(byCategory.series.any { it.id == ChispaCatalogSeed.SERIES_NUERA_ID })

        val empty = ChispaViewModel.computeSearchResults(
            query = "XYZ_NO_EXISTE_999",
            seriesList = ChispaCatalogSeed.defaultSeries,
            episodeList = ChispaCatalogSeed.defaultEpisodes
        )
        assertTrue(empty.series.isEmpty())
        assertTrue(empty.episodes.isEmpty())
        assertTrue(empty.categories.isEmpty())
    }

    @Test
    fun `ad architecture tracks banners, interstitials, rewarded previews, and enforces playback lock`() {
        val provider = TestModeAdProvider()
        val engine = AdEngine(provider = provider)
        val config = MonetizationConfig(
            adsTestMode = true,
            firstInterstitialActions = 3L,
            repeatInterstitialActions = 5L
        )

        // Check placements carry Google test ad unit IDs
        assertTrue(AdPlacement.BANNER_POPULAR.testAdUnitId.startsWith("ca-app-pub-3940256099942544/"))
        assertTrue(AdPlacement.INTERSTITIAL_NAV.testAdUnitId.startsWith("ca-app-pub-3940256099942544/"))

        assertEquals(3, engine.actionsUntilNextInterstitial(config))
        engine.registerCountableAction("tab_1", config, isUserPremium = false)
        assertEquals(2, engine.actionsUntilNextInterstitial(config))

        // Banner impression works outside playback
        assertTrue(engine.canShowBanner(isUserPremium = false))
        engine.recordBannerDisplayed(AdPlacement.BANNER_POPULAR.placementId, isUserPremium = false)
        engine.recordRewardedPreviewUnlocked("cenizas_ep_10")

        // Playback lock blocks banners & interstitials cleanly
        engine.setPlaybackOrCountdownActive(true)
        assertFalse(engine.canShowBanner(isUserPremium = false))
        engine.recordBannerDisplayed(AdPlacement.BANNER_NOVEDADES.placementId, isUserPremium = false)
        assertNull(engine.registerCountableAction("a_2", config, isUserPremium = false))
        assertNull(engine.registerCountableAction("a_3", config, isUserPremium = false))

        val metrics = engine.getMetrics(config)
        assertEquals(1, metrics.bannerImpressions)
        assertEquals(0, metrics.interstitialImpressions)
        assertEquals(1, metrics.rewardedPreviewImpressions)
        assertTrue(metrics.isPlaybackLocked)
        assertEquals(1, provider.getImpressionCountByFormat(AdFormat.BANNER))
    }

    @Test
    fun `cdn validator enforces https urls and well-formed subtitle cues`() {
        assertTrue(ChispaCdnValidator.isValidHttpsUrl("https://cdn.chispa.tv/ep1.m3u8"))
        assertFalse(ChispaCdnValidator.isValidHttpsUrl("http://cdn.chispa.tv/ep1.m3u8"))
        assertFalse(ChispaCdnValidator.isValidHttpsUrl("   "))
        assertFalse(ChispaCdnValidator.isValidHttpsUrl("https://localhost/ep1.mp4"))
        assertFalse(ChispaCdnValidator.isValidHttpsUrl("https://cdn.chispa.tv/ep 1.mp4"))

        assertTrue(ChispaCdnValidator.isValidSubtitleJson("[]"))
        assertTrue(
            ChispaCdnValidator.isValidSubtitleJson(
                """[{"startSecond":0,"endSecond":6,"speaker":"Elena","text":"No me vas a silenciar."}]"""
            )
        )
        assertFalse(ChispaCdnValidator.isValidSubtitleJson("{invalid-json"))
        assertFalse(
            ChispaCdnValidator.isValidSubtitleJson(
                """[{"startSecond":12,"endSecond":4,"speaker":"Elena","text":"Orden invertido"}]"""
            )
        )
    }

    @Test
    fun `play billing product mapping and gdpr consent sync match expected defaults`() {
        val (monthlyId, monthlyType) = ChispaPlayProducts.playProductFor("subscription", "monthly")
        assertEquals("chispa_vip_monthly", monthlyId)
        assertEquals("subs", monthlyType)

        val (annualId, annualType) = ChispaPlayProducts.playProductFor("subscription", "annual")
        assertEquals("chispa_vip_annual", annualId)
        assertEquals("subs", annualType)

        val (epId, epType) = ChispaPlayProducts.playProductFor("episode", "ep_10")
        assertEquals("chispa_episode_unlock", epId)
        assertEquals("inapp", epType)

        val engine = AdEngine()
        val config = MonetizationConfig()
        assertFalse(engine.getMetrics(config).personalizedAdsAllowed)
        engine.setPersonalizedAdsAllowed(true)
        assertTrue(engine.getMetrics(config).personalizedAdsAllowed)
    }

    @Test
    fun `verified tvod episode payment unlocks episode while pending does not`() {
        val premiumEp = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 10L }
        assertTrue(premiumEp.premium)

        val pendingState = com.example.viewmodel.ChispaUiState(
            verifiedPayments = listOf(
                com.example.model.PaymentRecord(
                    id = "pay_1",
                    userId = "u1",
                    amountCents = 99L,
                    status = "pending_verification",
                    itemType = "episode",
                    itemId = premiumEp.id
                )
            )
        )
        assertFalse(pendingState.isEpisodeUnlocked(premiumEp))
        assertTrue(pendingState.hasPendingPaymentVerification)

        val verifiedState = pendingState.copy(
            verifiedPayments = listOf(
                pendingState.verifiedPayments.first().copy(status = "verified")
            )
        )
        assertTrue(verifiedState.isEpisodeUnlocked(premiumEp))
    }

    @Test
    fun `admob unit resolver keeps Google test ids in test mode and uses production ids when live`() {
        val liveBanner = "ca-app-pub-1234567890123456/1111111111"
        val liveInterstitial = "ca-app-pub-1234567890123456/2222222222"
        val liveRewarded = "ca-app-pub-1234567890123456/3333333333"

        val testConfig = MonetizationConfig(
            adsTestMode = true,
            admobBannerUnitId = liveBanner,
            admobInterstitialUnitId = liveInterstitial,
            admobRewardedUnitId = liveRewarded
        )
        assertEquals(
            AdPlacement.BANNER_POPULAR.testAdUnitId,
            AdPlacement.resolveBannerUnitId(AdPlacement.BANNER_POPULAR.placementId, testConfig)
        )
        assertEquals(
            AdPlacement.INTERSTITIAL_NAV.testAdUnitId,
            AdPlacement.resolveInterstitialUnitId(AdPlacement.INTERSTITIAL_NAV.placementId, testConfig)
        )
        assertEquals(
            AdPlacement.REWARDED_PREVIEW.testAdUnitId,
            AdPlacement.resolveRewardedUnitId(testConfig)
        )

        val liveConfig = testConfig.copy(adsTestMode = false)
        assertEquals(liveBanner, AdPlacement.resolveBannerUnitId(AdPlacement.BANNER_POPULAR.placementId, liveConfig))
        assertEquals(liveInterstitial, AdPlacement.resolveInterstitialUnitId(AdPlacement.INTERSTITIAL_NAV.placementId, liveConfig))
        assertEquals(liveRewarded, AdPlacement.resolveRewardedUnitId(liveConfig))
    }

    @Test
    fun `multiple verified episode purchases unlock independently without unlocking unpaid episodes`() {
        val ep9 = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 9L }.copy(premium = true)
        val ep10 = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 10L }.copy(premium = true)

        val state = com.example.viewmodel.ChispaUiState(
            verifiedPayments = listOf(
                com.example.model.PaymentRecord(
                    id = "pay_ep9",
                    userId = "u1",
                    amountCents = 99L,
                    status = "verified",
                    itemType = "episode",
                    itemId = ep9.id
                )
            )
        )
        assertTrue(state.isEpisodeUnlocked(ep9))
        assertFalse(state.isEpisodeUnlocked(ep10))
    }

    @Test
    fun `coin economy check-in ladder, coin packs mapping, and play billing product lookup match specification`() {
        val expectedLadder = listOf(10L, 15L, 20L, 25L, 30L, 40L, 60L)
        for (day in 1..7) {
            assertEquals(expectedLadder[day - 1], com.example.model.ChispaCoinEconomy.coinsForDayStreak(day))
        }
        assertEquals(100L, com.example.model.ChispaCoinEconomy.coinsForPackItem("coins_100"))
        assertEquals(500L, com.example.model.ChispaCoinEconomy.coinsForPackItem("coins_500"))
        assertEquals(1200L, com.example.model.ChispaCoinEconomy.coinsForPackItem("coins_1200"))

        val (coinId, coinType) = ChispaPlayProducts.playProductFor("coins", "coins_500")
        assertEquals(ChispaPlayProducts.COINS_500_ID, coinId)
        assertEquals("inapp", coinType)
    }

    @Test
    fun `coin unlock flags, effectiveCoinCost, and daily rewarded ad cap work cleanly`() {
        val ep10 = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 10L }.copy(coinCost = 25L)
        val epZeroCost = ep10.copy(id = "ep_fallback", coinCost = 0L)
        val today = com.example.data.LocalChispaStore.currentUtcDate()

        val state = com.example.viewmodel.ChispaUiState(
            monetizationConfig = MonetizationConfig(dailyRewardedAdLimit = 3L, defaultEpisodeCoinCost = 18L),
            localSnapshot = com.example.data.LocalChispaSnapshot(
                unlockedWithCoinsEpisodeIds = listOf(ep10.id),
                rewardedAdsWatchedDate = today,
                rewardedAdsWatchedToday = 3
            )
        )

        assertTrue(state.isEpisodeUnlocked(ep10))
        assertFalse(state.isEpisodeUnlocked(epZeroCost))
        assertEquals(25L, state.effectiveCoinCost(ep10))
        assertEquals(18L, state.effectiveCoinCost(epZeroCost))
        assertEquals(0, state.rewardedAdsRemainingToday)
        assertTrue(state.isDailyRewardedCapReached)

        val cloudWalletState = com.example.viewmodel.ChispaUiState(
            userWallet = com.example.model.UserWallet(
                userId = "u1",
                coinBalance = 120L,
                checkInStreak = 4L,
                lastCheckInDate = today,
                unlockedEpisodeIds = listOf(epZeroCost.id)
            )
        )
        assertTrue(cloudWalletState.isEpisodeUnlocked(epZeroCost))
        assertEquals(120L, cloudWalletState.effectiveCoinBalance)
        assertFalse(cloudWalletState.canClaimDailyCheckIn)
    }

    @Test
    fun `catalog genres cover all 12 required verticals and search matches series tags`() {
        assertEquals(12, com.example.model.CHISPA_CATALOG_GENRES.size)
        val required = listOf(
            "Romance", "Drama", "Traición", "Venganza", "Millonarios", "Mafia",
            "Suspense", "Fantasía", "Ciencia ficción", "Terror", "Acción", "Historias familiares"
        )
        assertTrue(com.example.model.CHISPA_CATALOG_GENRES.containsAll(required))

        val results = ChispaViewModel.computeSearchResults(
            query = "Millonarios",
            seriesList = ChispaCatalogSeed.defaultSeries,
            episodeList = ChispaCatalogSeed.defaultEpisodes
        )
        assertTrue(results.series.isNotEmpty())
        assertTrue(results.categories.any { it.equals("Millonarios", ignoreCase = true) })
    }

    @Test
    fun `approved script lock blocks automatic overwrite unless explicit admin override is true`() {
        val approvedEp = com.example.model.StudioEpisodeDraft(
            id = "ep_1",
            episodeNumber = 1L,
            title = "El Testamento",
            scriptApproved = true
        )
        assertFalse(ChispaViewModel.canOverwriteScript(approvedEp, explicitAdminOverride = false))
        assertTrue(ChispaViewModel.canOverwriteScript(approvedEp, explicitAdminOverride = true))

        val draftEp = approvedEp.copy(scriptApproved = false)
        assertTrue(ChispaViewModel.canOverwriteScript(draftEp, explicitAdminOverride = false))
    }

    @Test
    fun `studio serialization builds timed subtitle cues and markdown script export`() {
        val scenes = listOf(
            com.example.model.StudioScene(
                sceneNumber = 1,
                charactersPresent = listOf("Elena", "Mateo"),
                location = "Ático nocturno",
                visualDescription = "Lluvia tras los cristales.",
                dialogues = listOf(
                    com.example.model.StudioDialogueLine("Elena", "elena", "Sabía que volverías.", "fría"),
                    com.example.model.StudioDialogueLine("Mateo", "mateo", "Solo vengo por la verdad.", "tenso")
                ),
                estimatedSeconds = 12,
                shotType = "Primer plano",
                cameraMovement = "Paneo lento",
                musicAndAmbiance = "Cuerdas tensas",
                visualPrompt = "Vertical 9:16 noir penthouse rain"
            )
        )
        val cues = com.example.model.StudioSerialization.buildSubtitleCuesFromScenes(scenes)
        assertEquals(2, cues.size)
        assertEquals(0, cues[0].startSecond)
        assertTrue(cues[1].startSecond > 0)

        val project = com.example.model.StudioProject(title = "Heredera en Sombras", genre = "Venganza")
        val draft = com.example.model.StudioEpisodeDraft(
            episodeNumber = 1L,
            title = "La Firma",
            openingHook = "Una copa cae al suelo en cámara lenta.",
            synopsis = "Elena descubre el fraude.",
            cliffhanger = "La puerta se abre detrás de ella.",
            scenesJson = com.example.model.StudioSerialization.encodeScenes(scenes)
        )
        val md = com.example.model.StudioSerialization.exportEpisodeMarkdown(project, draft)
        assertTrue(md.contains("# Heredera en Sombras — Episodio 1: La Firma"))
        assertTrue(md.contains("Escena 1 — Ático nocturno"))
        assertTrue(md.contains("Prompt Imagen/Vídeo"))
    }

    @Test
    fun `scheduled release validator and production json pack export work accurately`() {
        val fixedNow = 1770000000000L // ~2026-02 UTC
        assertTrue(ChispaCdnValidator.isReleaseWindowOpen("", fixedNow))
        assertTrue(ChispaCdnValidator.isReleaseWindowOpen("2025-01-10 20:00", fixedNow))
        assertFalse(ChispaCdnValidator.isReleaseWindowOpen("2029-12-31 23:59", fixedNow))

        val scenes = listOf(
            com.example.model.StudioScene(
                sceneNumber = 1,
                charactersPresent = listOf("Elena"),
                location = "Vestíbulo",
                visualDescription = "Plano vertical tenso.",
                dialogues = listOf(
                    com.example.model.StudioDialogueLine("Elena", "elena", "Ya es tarde para excusas.", "seca")
                ),
                estimatedSeconds = 18,
                shotType = "Primer plano 9:16",
                cameraMovement = "Push-in lento",
                musicAndAmbiance = "Violonchelo tenso",
                visualPrompt = "9:16 dark luxury marble foyer dramatic lighting",
                audioPrompt = "Female voice cold whisper with faint rain reverb"
            )
        )
        val project = com.example.model.StudioProject(
            projectId = "proj_1",
            title = "Velo de Cristal",
            posterUrl = "https://cdn.chispa.tv/posters/velo.jpg",
            genre = "Suspense",
            seriesBibleJson = com.example.model.StudioSerialization.encodeBible(
                com.example.model.SeriesBible(
                    characters = listOf(com.example.model.CharacterSheet(name = "Elena", role = "Protagonista"))
                )
            )
        )
        val draft = com.example.model.StudioEpisodeDraft(
            episodeNumber = 1L,
            title = "El Sobre",
            openingHook = "Una llave cae al mármol.",
            cliffhanger = "La cámara revela la firma falsa.",
            scenesJson = com.example.model.StudioSerialization.encodeScenes(scenes)
        )
        val jsonOut = com.example.model.StudioSerialization.exportProductionPackJson(project, draft)
        assertTrue(jsonOut.contains("vertical_microdrama_9_16"))
        assertTrue(jsonOut.contains("9:16 dark luxury marble foyer dramatic lighting"))
        assertTrue(jsonOut.contains("Female voice cold whisper with faint rain reverb"))

        val dispatchUrl = com.example.data.ChispaPaymentVerifier.deriveEndpointUrl(
            "https://us-central1-chispa.cloudfunctions.net/verifyGooglePlayPurchase",
            "dispatchStudioMediaJob"
        )
        assertEquals(
            "https://us-central1-chispa.cloudfunctions.net/dispatchStudioMediaJob",
            dispatchUrl
        )
    }

    @Test
    fun `recentReleases filters out unpublished draft episodes while preserving public releases`() {
        val flagshipSeries = ChispaCatalogSeed.defaultSeries.first { it.id == ChispaCatalogSeed.SERIES_CENIZAS_ID }
        val draftEp = Episode(
            id = "cenizas_ep_99_draft",
            seriesId = flagshipSeries.id,
            episodeNumber = 99L,
            title = "Borrador privado",
            status = "draft",
            visibility = "public"
        )
        val liveEp = Episode(
            id = "cenizas_ep_01",
            seriesId = flagshipSeries.id,
            episodeNumber = 1L,
            title = "La noche del incendio",
            status = "pending_video",
            visibility = "public"
        )
        val state = com.example.viewmodel.ChispaUiState(
            series = listOf(flagshipSeries),
            episodes = listOf(liveEp, draftEp)
        )
        assertEquals(1, state.recentReleases.size)
        assertEquals("cenizas_ep_01", state.recentReleases.first().second.id)
    }

    @Test
    fun `microdrama model supports kotlinx serialization, firestore default constructor, metadata, category, favorites, and rules-aligned payloads`() {
        val noArgInstance = com.example.model.MicroDrama()
        assertEquals("", noArgInstance.id)
        assertEquals(90L, noArgInstance.durationSeconds)
        assertEquals("public", noArgInstance.visibility)
        assertFalse(noArgInstance.favorite)
        assertFalse(noArgInstance.isFavorite)
        assertEquals("Drama", noArgInstance.effectiveCategory)

        val nowTs = com.google.firebase.Timestamp(java.util.Date(1770000000000L))
        val metadata = com.example.model.MicroDramaMetadata(
            durationSeconds = 95L,
            aspectRatio = "9:16",
            language = "Español",
            releaseYear = 2025,
            director = "Sofía Márquez",
            cast = listOf("Elena Vargas", "Mateo Valmont"),
            tags = listOf("Traición", "Lujo"),
            ageRating = "+16"
        )
        val microdrama = com.example.model.MicroDrama(
            id = "md_cenizas_01",
            title = "La llave de la caja fuerte",
            videoUrl = "https://cdn.chispa.tv/cenizas/ep01.m3u8",
            description = "Elena descubre los documentos ocultos antes de la gala.",
            genre = "Drama",
            category = com.example.model.MicroDramaCategory.VENGANZA.firestoreValue,
            thumbnailUrl = null,
            durationSeconds = 95L,
            seriesId = "series_cenizas",
            episodeNumber = 1L,
            favorite = true,
            favoriteCount = 420L,
            likesCount = 128L,
            metadata = metadata,
            visibility = "public",
            createdAt = nowTs,
            updatedAt = nowTs
        )

        assertTrue(microdrama.hasValidVideoUrl)
        assertTrue(microdrama.isFavorite)
        assertEquals("Venganza", microdrama.effectiveCategory)
        assertEquals(com.example.model.MicroDramaCategory.VENGANZA, com.example.model.MicroDramaCategory.fromValue("Venganza"))
        assertEquals(com.example.model.MicroDramaCategory.DRAMA, com.example.model.MicroDramaCategory.fromValue("desconocida"))

        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val encoded = json.encodeToString(com.example.model.Microdrama.serializer(), microdrama)
        val decoded = json.decodeFromString(com.example.model.Microdrama.serializer(), encoded)
        assertEquals(microdrama.id, decoded.id)
        assertEquals(microdrama.title, decoded.title)
        assertEquals(microdrama.videoUrl, decoded.videoUrl)
        assertEquals(microdrama.description, decoded.description)
        assertEquals(microdrama.genre, decoded.genre)
        assertEquals(microdrama.category, decoded.category)
        assertTrue(decoded.favorite)
        assertEquals(420L, decoded.favoriteCount)
        assertEquals(128L, decoded.likesCount)
        assertEquals("Sofía Márquez", decoded.metadata.director)
        assertEquals(nowTs.seconds, decoded.createdAt?.seconds)

        val createMap = microdrama.toCreateMap()
        assertFalse("id must not be inside Firestore document body", createMap.containsKey("id"))
        assertFalse("null optional fields must be omitted", createMap.containsKey("thumbnailUrl"))
        assertTrue(createMap.containsKey("createdAt"))
        assertTrue(createMap.containsKey("updatedAt"))
        assertEquals("Drama", createMap["genre"])
        assertEquals("Venganza", createMap["category"])
        assertEquals(128L, createMap["likesCount"])
        assertTrue(createMap["metadata"] is Map<*, *>)

        val clampedCreateMap = microdrama.copy(likesCount = -5L).toCreateMap()
        assertEquals(0L, clampedCreateMap["likesCount"])

        val updateMap = microdrama.toUpdateMap()
        assertFalse("update must not mutate createdAt", updateMap.containsKey("createdAt"))
        assertTrue(updateMap.containsKey("updatedAt"))
        assertEquals(128L, updateMap["likesCount"])

        val favDoc = com.example.model.UserMicroDramaFavorite(
            id = "md_cenizas_01",
            userId = "user_1",
            microdramaId = "md_cenizas_01",
            favorite = true,
            updatedAt = nowTs
        )
        assertTrue(favDoc.isFavorite)

        val flagshipSeries = ChispaCatalogSeed.defaultSeries.first { it.id == ChispaCatalogSeed.SERIES_CENIZAS_ID }
            .copy(likesCount = 75L)
        val firstEp = ChispaCatalogSeed.defaultEpisodes.first { it.episodeNumber == 1L }
            .copy(videoUrl = "https://cdn.chispa.tv/cenizas/ep01.mp4", likesCount = 92L)
        val projected = com.example.model.MicroDrama.fromSeriesAndEpisode(flagshipSeries, firstEp, favorite = true)
        assertEquals(firstEp.title, projected.title)
        assertEquals(firstEp.videoUrl, projected.videoUrl)
        assertEquals(flagshipSeries.category, projected.genre)
        assertEquals(flagshipSeries.category, projected.category)
        assertEquals(flagshipSeries.id, projected.seriesId)
        assertEquals(92L, projected.likesCount)
        assertTrue(projected.favorite)
        assertEquals("9:16", projected.metadata.aspectRatio)
    }

    @Test
    fun `deriveEndpointUrl handles function url, trailing slash, domain root, and rejects insecure urls`() {
        assertEquals(
            "https://us-central1-chispa-app.cloudfunctions.net/claimDailyCheckIn",
            com.example.data.ChispaPaymentVerifier.deriveEndpointUrl(
                "https://us-central1-chispa-app.cloudfunctions.net/verifyGooglePlayPurchase",
                "claimDailyCheckIn"
            )
        )
        assertEquals(
            "https://us-central1-chispa-app.cloudfunctions.net/dispatchStudioMediaJob",
            com.example.data.ChispaPaymentVerifier.deriveEndpointUrl(
                "https://us-central1-chispa-app.cloudfunctions.net/",
                "dispatchStudioMediaJob"
            )
        )
        assertEquals(
            "https://api.chispa.tv/unlockEpisodeWithCoins",
            com.example.data.ChispaPaymentVerifier.deriveEndpointUrl(
                "https://api.chispa.tv",
                "unlockEpisodeWithCoins"
            )
        )
        assertEquals(
            null,
            com.example.data.ChispaPaymentVerifier.deriveEndpointUrl(
                "http://insecure.chispa.tv/verifyGooglePlayPurchase",
                "claimDailyCheckIn"
            )
        )
    }

    @Test
    fun `unlocked episode via purchase snapshot unlocks premium episode without touching rewarded ad counter`() {
        val pendingSnap = com.example.data.LocalChispaSnapshot(
            pendingEpisodePurchaseId = "ep_vip_08",
            rewardedAdsWatchedToday = 0
        )
        assertEquals("ep_vip_08", pendingSnap.pendingEpisodePurchaseId)

        val purchasedSnap = pendingSnap.copy(
            unlockedEpisodeIds = listOf("ep_vip_08"),
            pendingEpisodePurchaseId = null
        )
        assertEquals(null, purchasedSnap.pendingEpisodePurchaseId)
        assertTrue("ep_vip_08" in purchasedSnap.unlockedEpisodeIds)
        assertEquals(0, purchasedSnap.rewardedAdsWatchedToday)

        val ep = com.example.model.Episode(
            id = "ep_vip_08",
            seriesId = "series_1",
            episodeNumber = 8L,
            title = "El secreto final",
            premium = true
        )
        val uiState = com.example.viewmodel.ChispaUiState(localSnapshot = purchasedSnap)
        assertTrue(uiState.isEpisodeUnlocked(ep))
    }

    @Test
    fun `player playback state tracks standaloneMicroDramaId and keeps series likesCount consistent`() {
        val defaultPlayerState = com.example.viewmodel.PlayerPlaybackUiState()
        assertEquals(null, defaultPlayerState.standaloneMicroDramaId)

        val standaloneSeries = ChispaCatalogSeed.defaultSeries.first().copy(
            id = "md_standalone_01",
            likesCount = 21L,
            episodeCount = 1L
        )
        val standaloneEpisode = ChispaCatalogSeed.defaultEpisodes.first().copy(
            id = "md_standalone_01",
            seriesId = "md_standalone_01",
            episodeNumber = 1L,
            likesCount = 21L
        )
        val activeState = com.example.viewmodel.PlayerPlaybackUiState(
            series = standaloneSeries,
            episode = standaloneEpisode,
            allSeriesEpisodes = listOf(standaloneEpisode),
            standaloneMicroDramaId = "md_standalone_01"
        )
        assertEquals("md_standalone_01", activeState.standaloneMicroDramaId)
        assertEquals(21L, activeState.series?.likesCount)
        assertEquals(21L, activeState.episode?.likesCount)
    }

    @Test
    fun `UserMicroDramaListItem, inMyList flag, and ChispaUiState myListMicroDramas stay consistent`() {
        val ts = com.google.firebase.Timestamp(java.util.Date(1770000000000L))
        val item = com.example.model.UserMicroDramaListItem(
            id = "md_watch_later_1",
            userId = "user_1",
            microdramaId = "md_watch_later_1",
            addedAt = ts
        )
        assertEquals("md_watch_later_1", item.microdramaId)
        assertEquals(ts, item.addedAt)

        val bookmarked = com.example.model.MicroDrama(
            id = "md_watch_later_1",
            title = "Ver Más Tarde",
            videoUrl = "https://cdn.chispa.tv/md/later.m3u8",
            description = "Guardado por el usuario",
            genre = "Suspense",
            inMyList = true
        )
        val byIdOnly = com.example.model.MicroDrama(
            id = "md_watch_later_2",
            title = "Guardado Por Id",
            videoUrl = "https://cdn.chispa.tv/md/id.m3u8",
            description = "Hydrated by id set",
            genre = "Romance",
            inMyList = false
        )
        val other = com.example.model.MicroDrama(
            id = "md_other",
            title = "Otro",
            videoUrl = "https://cdn.chispa.tv/md/other.m3u8",
            description = "No guardado",
            genre = "Drama",
            inMyList = false
        )
        assertTrue(bookmarked.isBookmarked)
        assertFalse(bookmarked.toCreateMap().containsKey("inMyList"))

        val state = com.example.viewmodel.ChispaUiState(
            microDramas = listOf(bookmarked, byIdOnly, other),
            myListMicroDramaIds = setOf("md_watch_later_2")
        )
        assertEquals(listOf("md_watch_later_1", "md_watch_later_2"), state.myListMicroDramas.map { it.id })
    }

    @Test
    fun `AnalyticsSummaryDoc toAnalyticsSummary computes fallback average watch seconds and sorts maps`() {
        val doc = com.example.model.AnalyticsSummaryDoc(
            registeredUsers = 120L,
            activeUsers = 85L,
            subscribersCount = 14L,
            blockedUsersCount = 2L,
            totalPlaybacks = 40L,
            completedEpisodes = 25L,
            averageWatchSeconds = 0L,
            totalWatchSeconds = 1_800L,
            abandonCount = 5L,
            premiumConversions = 6L,
            conversionRatePct = 12.5,
            coinPurchasesCount = 9L,
            verifiedRevenueCents = 4990L,
            retentionByEpisode = mapOf("10" to 12L, "1" to 40L, "2" to 31L, "invalid" to 99L),
            popularSeriesMap = mapOf("series_b" to 15L, "series_a" to 42L),
            revenueBySeriesMap = mapOf("series_b" to 990L, "series_a" to 4000L)
        )

        val summary = doc.toAnalyticsSummary()
        assertEquals(120, summary.registeredUsers)
        assertEquals(45, summary.averageWatchSeconds)
        assertEquals(listOf(1L, 2L, 10L), summary.retentionByEpisode.keys.toList())
        assertEquals(40, summary.retentionByEpisode[1L])
        assertEquals(listOf("series_a" to 42, "series_b" to 15), summary.popularSeriesIds)
        assertEquals(listOf("series_a" to 4000L, "series_b" to 990L), summary.revenueBySeries)

        val explicitAvgDoc = doc.copy(averageWatchSeconds = 72L, conversionRatePct = 150.0)
        val explicitSummary = explicitAvgDoc.toAnalyticsSummary()
        assertEquals(72, explicitSummary.averageWatchSeconds)
        assertEquals(100.0, explicitSummary.conversionRatePct, 0.001)
    }

    @Test
    fun `ChispaTelemetry sanitizeMessage scrubs bearer tokens, emails, and handles blank strings`() {
        assertEquals("unknown", com.example.data.ChispaTelemetry.sanitizeMessage(null))
        assertEquals("unknown", com.example.data.ChispaTelemetry.sanitizeMessage("   "))

        val raw = "Failed auth Bearer eyJhbGciOiJIUzI1NiJ9.abc_123 for user elena.valmont+test@chispa.tv"
        val sanitized = com.example.data.ChispaTelemetry.sanitizeMessage(raw)
        assertFalse(sanitized.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(sanitized.contains("elena.valmont"))
        assertTrue(sanitized.contains("Bearer [REDACTED]"))
        assertTrue(sanitized.contains("[EMAIL]"))

        val veryLong = "x".repeat(300)
        assertEquals(240, com.example.data.ChispaTelemetry.sanitizeMessage(veryLong).length)
    }

    @Test
    fun `ChispaUiState rewardedAdsWatchedToday enforces max of local and cloud quotas for today`() {
        val today = com.example.data.LocalChispaStore.currentUtcDate()
        val stateCloudHigher = com.example.viewmodel.ChispaUiState(
            monetizationConfig = MonetizationConfig(dailyRewardedAdLimit = 5L),
            localSnapshot = com.example.data.LocalChispaSnapshot(
                rewardedAdsWatchedDate = today,
                rewardedAdsWatchedToday = 2
            ),
            userWallet = com.example.model.UserWallet(
                userId = "uid_1",
                rewardedAdsWatchedDate = today,
                rewardedAdsWatchedToday = 5L
            )
        )
        assertEquals(5, stateCloudHigher.rewardedAdsWatchedToday)
        assertEquals(0, stateCloudHigher.rewardedAdsRemainingToday)
        assertTrue(stateCloudHigher.isDailyRewardedCapReached)

        val stateStaleDate = stateCloudHigher.copy(
            localSnapshot = com.example.data.LocalChispaSnapshot(
                rewardedAdsWatchedDate = "1999-01-01",
                rewardedAdsWatchedToday = 5
            ),
            userWallet = com.example.model.UserWallet(
                userId = "uid_1",
                rewardedAdsWatchedDate = "1999-01-01",
                rewardedAdsWatchedToday = 5L
            )
        )
        assertEquals(0, stateStaleDate.rewardedAdsWatchedToday)
        assertEquals(5, stateStaleDate.rewardedAdsRemainingToday)
        assertFalse(stateStaleDate.isDailyRewardedCapReached)
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @Test
    fun `ChispaMediaCache buildLoadControl returns bounded fast-start DefaultLoadControl`() {
        val loadControl = com.example.data.ChispaMediaCache.buildLoadControl()
        assertNotNull(loadControl)
        assertNotNull(loadControl.allocator)
    }

    @Test
    fun `ChispaDeepLinkParser parses App Links, custom schemes, query episodes, and rejects unsafe inputs`() {
        val seriesTarget = com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/series/series_cenizas")
        assertEquals(com.example.data.ChispaDeepLinkTarget.Series("series_cenizas"), seriesTarget)

        val wwwEpisodeTarget = com.example.data.ChispaDeepLinkParser.parse("https://www.chispa.tv/series/series_cenizas/ep/2")
        assertEquals(com.example.data.ChispaDeepLinkTarget.Episode("series_cenizas", 2L), wwwEpisodeTarget)

        val queryEpisodeTarget = com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/series/series_cenizas?ep=3")
        assertEquals(com.example.data.ChispaDeepLinkTarget.Episode("series_cenizas", 3L), queryEpisodeTarget)

        val customEpisodeTarget = com.example.data.ChispaDeepLinkParser.parse("chispa://series/series_cenizas/ep/4")
        assertEquals(com.example.data.ChispaDeepLinkTarget.Episode("series_cenizas", 4L), customEpisodeTarget)

        val microDramaTarget = com.example.data.ChispaDeepLinkParser.parse("chispa://microdrama/md_1")
        assertEquals(com.example.data.ChispaDeepLinkTarget.MicroDrama("md_1"), microDramaTarget)

        assertEquals(com.example.data.ChispaDeepLinkTarget.CheckIn, com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/checkin"))
        assertEquals(com.example.data.ChispaDeepLinkTarget.CheckIn, com.example.data.ChispaDeepLinkParser.parse("chispa://checkin"))
        assertEquals(com.example.data.ChispaDeepLinkTarget.MyList, com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/mylist"))
        assertEquals(com.example.data.ChispaDeepLinkTarget.MyList, com.example.data.ChispaDeepLinkParser.parse("chispa://mylist"))

        // Security / invalid inputs
        assertNull(com.example.data.ChispaDeepLinkParser.parse(null))
        assertNull(com.example.data.ChispaDeepLinkParser.parse("https://evil.example.com/series/series_cenizas"))
        assertNull(com.example.data.ChispaDeepLinkParser.parse("http://chispa.tv/series/series_cenizas"))
        assertNull(com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/series/.."))
        assertNull(com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/series/series_cenizas/ep/0"))
        assertNull(com.example.data.ChispaDeepLinkParser.parse("https://chispa.tv/series/series_cenizas/ep/999"))

        // Canonical share builders round-trip cleanly
        val builtSeries = com.example.data.ChispaDeepLinkParser.buildSeriesShareUrl("series_cenizas")
        assertEquals(com.example.data.ChispaDeepLinkTarget.Series("series_cenizas"), com.example.data.ChispaDeepLinkParser.parse(builtSeries))

        val builtEpisode = com.example.data.ChispaDeepLinkParser.buildEpisodeShareUrl("series_cenizas", 5L)
        assertEquals(com.example.data.ChispaDeepLinkTarget.Episode("series_cenizas", 5L), com.example.data.ChispaDeepLinkParser.parse(builtEpisode))

        val builtMicro = com.example.data.ChispaDeepLinkParser.buildMicroDramaShareUrl("md_oportunidad")
        assertEquals(com.example.data.ChispaDeepLinkTarget.MicroDrama("md_oportunidad"), com.example.data.ChispaDeepLinkParser.parse(builtMicro))
    }

    @Test
    fun `ChispaNotifications allowlists channel IDs and hashes FCM device tokens deterministically`() {
        assertEquals(
            com.example.data.ChispaNotifications.CHANNEL_CHECKIN,
            com.example.data.ChispaNotifications.allowlistedChannelId("chispa_checkin")
        )
        assertEquals(
            com.example.data.ChispaNotifications.CHANNEL_VIP,
            com.example.data.ChispaNotifications.allowlistedChannelId("chispa_vip")
        )
        assertEquals(
            com.example.data.ChispaNotifications.CHANNEL_PREMIERES,
            com.example.data.ChispaNotifications.allowlistedChannelId("unknown_channel_spoof")
        )

        val hash1 = com.example.data.ChispaNotifications.tokenHashId("sample-fcm-token-abc123456789")
        val hash2 = com.example.data.ChispaNotifications.tokenHashId("sample-fcm-token-abc123456789")
        assertEquals(hash1, hash2)
        assertEquals(32, hash1.length)
        assertFalse(hash1.contains("sample-fcm-token"))
    }

    @Test
    fun `ContentReport defaults and StudioCostCatalog calculate valid episode production costs excluding failed jobs`() {
        val report = com.example.model.ContentReport(
            id = "rep_1",
            reporterUid = "user_1",
            targetType = "series",
            targetId = "series_cenizas",
            targetTitle = "Cenizas de Cristal",
            reason = "Problema técnico o de vídeo"
        )
        assertEquals("open", report.status)
        assertEquals("", report.resolutionNote)

        assertEquals(0.45, com.example.model.StudioCostCatalog.estimateForMediaKind("video"), 0.0001)
        assertEquals(0.04, com.example.model.StudioCostCatalog.estimateForMediaKind("image"), 0.0001)
        assertEquals(0.05, com.example.model.StudioCostCatalog.estimateForMediaKind("voice"), 0.0001)
        assertEquals(0.06, com.example.model.StudioCostCatalog.estimateForMediaKind("music"), 0.0001)

        val sceneWithJobs = com.example.model.StudioScene(
            sceneNumber = 1,
            location = "Ático",
            visualDescription = "Contraluz dramático",
            mediaJobs = listOf(
                com.example.model.SceneMediaJobState(
                    mediaKind = "video",
                    status = "completed",
                    jobId = "job_v1",
                    assetUrl = "https://cdn.chispa.tv/studio/v1.mp4",
                    estimatedCostUsd = 0.45
                ),
                com.example.model.SceneMediaJobState(
                    mediaKind = "voice",
                    status = "queued",
                    jobId = "job_voice1",
                    estimatedCostUsd = 0.05
                ),
                com.example.model.SceneMediaJobState(
                    mediaKind = "image",
                    status = "failed",
                    jobId = "job_img_err",
                    estimatedCostUsd = 0.04,
                    errorMessage = "Timeout del proveedor"
                )
            )
        )
        val encoded = com.example.model.StudioSerialization.encodeScenes(listOf(sceneWithJobs))
        val decoded = com.example.model.StudioSerialization.decodeScenes(encoded)
        assertEquals(1, decoded.size)
        assertEquals(3, decoded.first().mediaJobs.size)
        assertEquals("failed", decoded.first().mediaJobs[2].status)
        assertEquals("Timeout del proveedor", decoded.first().mediaJobs[2].errorMessage)

        val totalCost = com.example.model.StudioCostCatalog.calculateEpisodeCostUsd(decoded)
        assertEquals(0.51, totalCost, 0.0001)
    }
}



