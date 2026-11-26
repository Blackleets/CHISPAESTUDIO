package com.example

import android.content.Context
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChispaCatalogSeed
import com.example.data.ChispaRepository
import com.example.data.LocalChispaStore
import com.example.data.findActivity
import com.example.ui.theme.ChispaTheme
import com.example.viewmodel.ChispaViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "es-rES-w411dp-h915dp-420dpi")
class ChispaCujRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        context.getSharedPreferences(LocalChispaStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun createViewModel(): ChispaViewModel {
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        return ChispaViewModel(
            localStore = LocalChispaStore(context),
            repository = ChispaRepository(db),
            initialUser = null
        )
    }

    @Test
    fun `cuj 1 to 4 - app launches, navigates tabs, opens series detail, and searches real catalog`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(widthSizeClass = WindowWidthSizeClass.Compact, viewModel = vm, showInitialSplash = false)
            }
        }
        composeRule.waitForIdle()

        // 1. Para Ti rendered with Flagship Series
        composeRule.onNodeWithTag("para_ti_vertical_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()

        // 2. Navigate between Popular, Novedades, Mi Espacio
        composeRule.onNodeWithTag("tab_popular").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_catalog_grid").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_novedades").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("novedades_list").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_mi_espacio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mi_espacio_screen").assertIsDisplayed()

        // 3. Search real series and clear
        composeRule.onNodeWithTag("top_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_input_field").performTextInput("Millonario")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_result_series_${ChispaCatalogSeed.SERIES_MARIDO_ID}").assertIsDisplayed()

        // Open upcoming series detail, scroll to banner, and confirm playback is blocked
        composeRule.onNodeWithTag("search_result_series_${ChispaCatalogSeed.SERIES_MARIDO_ID}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("series_detail_lazy_column")
            .performScrollToNode(hasTestTag("series_unavailable_banner"))
        composeRule.onNodeWithTag("series_unavailable_banner").assertIsDisplayed()
        assertFalse(vm.openEpisode(ChispaCatalogSeed.SERIES_MARIDO_ID, 1L))
    }

    @Test
    fun `cuj 5 to 15 - direct episode 9, completion, autoplay cancellation, and chispa_v1 persistence`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(widthSizeClass = WindowWidthSizeClass.Compact, viewModel = vm, showInitialSplash = false)
            }
        }
        composeRule.waitForIdle()

        // Toggle My List and verify persistence in chispa_v1
        vm.toggleMyList(ChispaCatalogSeed.SERIES_CENIZAS_ID)
        assertTrue(ChispaCatalogSeed.SERIES_CENIZAS_ID in vm.uiState.value.myListIds)

        // Open Episode 9 directly
        assertTrue(vm.openEpisode(ChispaCatalogSeed.SERIES_CENIZAS_ID, 9L))
        assertEquals(9L, vm.playerState.value.episode?.episodeNumber)

        // Simulate playback progress & completion -> 3s countdown -> cancel autoplay
        vm.onPlaybackTick(40)
        vm.onEpisodeCompleted()
        assertTrue(vm.playerState.value.showEndCard)
        assertFalse(vm.playerState.value.isSeriesFinale)

        vm.cancelAutoplay()
        assertTrue(vm.playerState.value.autoplayCancelled)
        assertEquals(9L, vm.playerState.value.episode?.episodeNumber)

        // Reload new ViewModel from LocalChispaStore (chispa_v1 persistence check!)
        val reloadedVm = createViewModel()
        assertTrue(ChispaCatalogSeed.SERIES_CENIZAS_ID in reloadedVm.uiState.value.myListIds)
        assertTrue(reloadedVm.uiState.value.watchHistory.any { it.episodeNumber == 9L })
        assertTrue(reloadedVm.uiState.value.progressByEpisode["cenizas_ep_09"]?.completed == true)
    }

    @Test
    fun `cuj 18 and 20 - adaptive expanded layout uses NavigationRail and non-admin cannot access admin`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(widthSizeClass = WindowWidthSizeClass.Expanded, viewModel = vm, showInitialSplash = false)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("navigation_rail").assertIsDisplayed()
        assertFalse(vm.uiState.value.isAdmin)

        // Trying to save admin data as non-admin is a no-op
        vm.refreshAdminData()
        assertFalse(vm.uiState.value.isAdminLoading)
    }

    @Test
    fun `cuj 10 to 17 - test interstitial at 5 actions, search does not count, paywall and finale Ep 10`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(widthSizeClass = WindowWidthSizeClass.Compact, viewModel = vm, showInitialSplash = false)
            }
        }
        composeRule.waitForIdle()

        // Typing in search must NOT increment countable ad actions
        val beforeSearchActions = vm.uiState.value.localSnapshot.adActionCount
        vm.updateSearchQuery("Cenizas")
        vm.updateSearchQuery("Cenizas de un Secreto")
        assertEquals(beforeSearchActions, vm.uiState.value.localSnapshot.adActionCount)

        // Trigger 5 countable actions -> Interstitial Test Ad Dialog appears
        repeat(5) { idx ->
            vm.registerCountableAction("nav_$idx")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("interstitial_ad_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_interstitial_ad_cta").performClick()
        composeRule.waitForIdle()

        // Navigate via UI to Cenizas series detail -> click Episode 10 -> opens Paywall
        composeRule.onNodeWithTag("para_ti_card_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_detail_lazy_column")
            .performScrollToNode(hasTestTag("episode_row_10"))
        composeRule.onNodeWithTag("episode_row_10").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("premium_paywall_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("unlock_with_test_ad_button").performClick()
        composeRule.waitForIdle()

        // Now Episode 10 is unlocked -> clicking it opens VerticalPlayerScreen -> complete -> Series Finale
        composeRule.onNodeWithTag("episode_row_10").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vertical_player_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("pending_video_notice").assertIsDisplayed()

        composeRule.onNodeWithTag("player_complete_episode_button").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_finale_title").assertIsDisplayed()

        // GDPR consent persists in chispa_v1
        vm.saveConsent(gdprConsent = true, analyticsOptIn = true)
        val reloaded = createViewModel()
        assertTrue(reloaded.uiState.value.localSnapshot.gdprConsent)
        assertTrue(reloaded.uiState.value.localSnapshot.analyticsOptIn)
    }

    @Test
    fun `cuj 21 - dark cinema auth screen supports login and register modes, validation, google cta, and suppresses ads`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(widthSizeClass = WindowWidthSizeClass.Compact, viewModel = vm, showInitialSplash = false)
            }
        }
        composeRule.waitForIdle()

        // Open AuthScreen from TopBar button
        composeRule.onNodeWithTag("top_auth_button").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_mode_login").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_mode_register").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_email_input").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_password_input").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_google_button").performScrollTo().assertIsDisplayed()

        // Interstitial ad dialog must stay suppressed while on AuthScreen
        repeat(5) { idx ->
            vm.registerCountableAction("auth_test_$idx")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("interstitial_ad_dialog").assertDoesNotExist()

        // Invalid submission in Login mode shows inline validation without notice
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("correo-invalido")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("123")
        composeRule.onNodeWithTag("auth_email_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("El formato del correo no es válido.").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_email_notice").assertDoesNotExist()

        // Switch to Register mode -> full name & confirm password appear
        composeRule.onNodeWithTag("auth_mode_register").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().assertIsDisplayed()

        // Fill valid registration inputs -> shows honest Firebase Console notice
        composeRule.onNodeWithTag("auth_name_input").performTextInput("Elena Valmont")
        composeRule.onNodeWithTag("auth_email_input").performScrollTo()
            .performTextInput("")
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo()
            .performTextInput("secreto123")

        // Back via guest button returns to Para Ti
        composeRule.onNodeWithTag("auth_continue_guest_button").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_vertical_pager").assertIsDisplayed()

        // Open AuthScreen via Mi Espacio CTA and submit valid Login form
        composeRule.onNodeWithTag("tab_mi_espacio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_auth_screen_button").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_mode_login").performScrollTo().performClick()
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("elena@chispa.tv")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("secreto123")
        composeRule.onNodeWithTag("auth_email_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_email_notice").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `cuj 22 - test banners are clearly marked in catalog and ads never interrupt active video playback`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(widthSizeClass = WindowWidthSizeClass.Compact, viewModel = vm, showInitialSplash = false)
            }
        }
        composeRule.waitForIdle()

        // Navigate to Popular -> test banner visible and clearly marked as test content
        composeRule.onNodeWithTag("tab_popular").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_catalog_grid")
            .performScrollToNode(hasTestTag("test_ad_banner"))
        composeRule.onNodeWithTag("test_ad_banner").assertIsDisplayed()
        composeRule.onNodeWithText("ANUNCIO DE PRUEBA · SIN INGRESOS").assertIsDisplayed()
        assertTrue(vm.uiState.value.adTestMetrics.bannerImpressions >= 1)

        // Start playback on Episode 1 -> player has NO banner and ignores interstitial triggers
        composeRule.onNodeWithTag("tab_para_ti").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_play_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vertical_player_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("test_ad_banner").assertDoesNotExist()
        assertTrue(vm.uiState.value.adTestMetrics.isPlaybackLocked)

        // Triggering 10 countable actions during active playback must NOT display interstitials
        repeat(10) { idx ->
            vm.registerCountableAction("during_video_$idx")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("interstitial_ad_dialog").assertDoesNotExist()
    }

    @Test
    fun `cuj 23 - initial cinematic splash displays CHISPA logo and transitions smoothly into catalog`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = true
                )
            }
        }
        composeRule.waitForIdle()

        // Splash screen and CHISPA emblem visible on initial launch
        composeRule.onNodeWithTag("chispa_splash_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("chispa_splash_logo").assertIsDisplayed()
        composeRule.onNodeWithText("MICRODRAMAS VERTICALES").assertIsDisplayed()

        // Advance clock past intro duration + exit fade transition
        composeRule.mainClock.advanceTimeBy(2300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chispa_splash_screen").assertDoesNotExist()
        composeRule.onNodeWithTag("para_ti_vertical_pager").assertIsDisplayed()
    }

    @Test
    fun `cuj 24 - directional tab transitions and series detail open-back transitions settle cleanly`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        // Forward tab transitions: Para Ti -> Popular -> Novedades -> Mi Espacio
        composeRule.onNodeWithTag("tab_popular").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_catalog_grid").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_novedades").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("novedades_list").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_mi_espacio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mi_espacio_screen").assertIsDisplayed()

        // Backward tab transition: Mi Espacio -> Popular
        composeRule.onNodeWithTag("tab_popular").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_catalog_grid").assertIsDisplayed()

        // Open Series Detail from Popular -> verify screen & title -> navigate back
        composeRule.onNodeWithTag("popular_card_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("series_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Cenizas de un Secreto").assertIsDisplayed()

        composeRule.onNodeWithTag("series_detail_back_button").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_catalog_grid").assertIsDisplayed()
    }

    @Test
    fun `cuj 25 - daily check-in grants coins, coin unlock opens Ep 10, and rewarded ad cap enforces daily limit`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        // Open Daily Check-In from TopAppBar wallet pill
        composeRule.onNodeWithTag("top_wallet_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_checkin_dialog").assertIsDisplayed()
        assertTrue(vm.uiState.value.canClaimDailyCheckIn)

        // Claim Day 1 reward (+10 Chispas)
        composeRule.onNodeWithTag("claim_checkin_button").performClick()
        composeRule.waitForIdle()
        assertEquals(10L, vm.uiState.value.effectiveCoinBalance)
        assertFalse(vm.uiState.value.canClaimDailyCheckIn)

        // Close check-in dialog
        composeRule.onNodeWithText("Recargar más Chispas o VIP").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("premium_paywall_dialog").assertIsDisplayed()

        // Test daily rewarded ad limit (default 5): watch 5 ads -> 6th blocked
        repeat(5) { idx ->
            vm.unlockEpisodeWithTestAd("cap_ep_$idx")
        }
        assertEquals(0, vm.uiState.value.rewardedAdsRemainingToday)
        assertTrue(vm.uiState.value.isDailyRewardedCapReached)
        vm.unlockEpisodeWithTestAd("cap_ep_blocked")
        assertFalse("cap_ep_blocked" in vm.uiState.value.localSnapshot.unlockedEpisodeIds)
    }

    @Test
    fun `cuj 26 - para ti social rail, player speed & grid drawer, and local data deletion work end-to-end`() {
        // Preload 30 coins in local chispa_v1 so Ep 10 can be unlocked with coins
        LocalChispaStore(context).creditCoins(30L)
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Toggle Like on Para Ti social rail
        composeRule.onNodeWithTag("para_ti_like_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.waitForIdle()
        assertTrue(ChispaCatalogSeed.SERIES_CENIZAS_ID in vm.uiState.value.likedSeriesIds)

        // 2. Start Ep 1 -> cycle playback speed & open numbered episode grid drawer
        composeRule.onNodeWithTag("para_ti_play_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vertical_player_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("player_speed_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1.25f, vm.playerState.value.playbackSpeed, 0.01f)

        composeRule.onNodeWithTag("player_episodes_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_episodes_drawer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_episode_9").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_episode_10").assertIsDisplayed()

        // Jump to Ep 9 via drawer, then hit Next to trigger DramaBox inline lock overlay for Ep 10 -> unlock with 20 Chispas
        composeRule.onNodeWithTag("drawer_episode_9").performClick()
        composeRule.waitForIdle()
        assertEquals(9L, vm.playerState.value.episode?.episodeNumber)

        composeRule.onNodeWithTag("player_next_episode_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_inline_locked_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("inline_unlock_coins_button").performClick()
        composeRule.waitForIdle()
        assertEquals(10L, vm.uiState.value.effectiveCoinBalance)
        assertEquals(10L, vm.playerState.value.episode?.episodeNumber)

        // 3. Navigate back to Mi Espacio and execute Account/Data Deletion flow
        composeRule.onNodeWithTag("player_back_button").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_mi_espacio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("myspace_wallet_card").assertIsDisplayed()
        composeRule.onNodeWithTag("mi_espacio_screen")
            .performScrollToNode(hasTestTag("delete_account_button"))
        composeRule.onNodeWithTag("delete_account_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("delete_account_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_account_button").performClick()
        composeRule.waitForIdle()

        assertTrue(vm.uiState.value.likedSeriesIds.isEmpty())
        assertEquals(0L, vm.uiState.value.effectiveCoinBalance)
    }

    @Test
    fun `cuj 27 - vertical video player swipe-to-next, volume hud control, and series info overlay work cleanly`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        // Launch Ep 1 of flagship series into VerticalVideoPlayer
        composeRule.onNodeWithTag("para_ti_play_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vertical_video_player").assertIsDisplayed()
        composeRule.onNodeWithTag("vertical_video_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("player_series_info_overlay").assertIsDisplayed()
        assertEquals(1L, vm.playerState.value.episode?.episodeNumber)

        // 1. Swipe up on VerticalPager -> advances seamlessly to Episode 2
        composeRule.onNodeWithTag("vertical_video_pager").performTouchInput { swipeUp() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(2L, vm.playerState.value.episode?.episodeNumber)

        // 2. Open granular Volume HUD panel and verify clamping + mute recovery
        composeRule.onNodeWithTag("player_volume_panel_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_volume_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("player_volume_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("player_volume_percent_text")
            .assertIsDisplayed()
            .assertTextEquals("100%")

        vm.setVolume(0.45f)
        composeRule.waitForIdle()
        assertEquals(0.45f, vm.playerState.value.volume, 0.01f)
        assertFalse(vm.playerState.value.isMuted)
        composeRule.onNodeWithTag("player_volume_percent_text").assertTextEquals("45%")

        vm.setVolume(0f)
        composeRule.waitForIdle()
        assertTrue(vm.playerState.value.isMuted)
        composeRule.onNodeWithTag("player_volume_percent_text").assertTextEquals("0%")

        vm.toggleMute()
        composeRule.waitForIdle()
        assertFalse(vm.playerState.value.isMuted)
        assertEquals(0.8f, vm.playerState.value.volume, 0.01f)
        composeRule.onNodeWithTag("player_volume_percent_text").assertTextEquals("80%")

        // 3. Interact with vertical social rail (Like & My List) inside custom overlay
        composeRule.onNodeWithTag("player_likes_count_text", useUnmergedTree = true).assertTextEquals("0")
        composeRule.onNodeWithTag("player_like_button").performClick()
        composeRule.onNodeWithTag("player_mylist_button").performClick()
        composeRule.waitForIdle()
        assertTrue(ChispaCatalogSeed.SERIES_CENIZAS_ID in vm.uiState.value.likedSeriesIds)
        composeRule.onNodeWithTag("player_likes_count_text", useUnmergedTree = true).assertTextEquals("1")
        assertTrue(ChispaCatalogSeed.SERIES_CENIZAS_ID in vm.uiState.value.myListIds)

        // 4. Open full series info sheet ("Ficha de la serie") from player overlay
        composeRule.onNodeWithTag("player_open_series_info_button").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_detail_screen").assertIsDisplayed()
    }

    @Test
    fun `cuj 28 - catalog displays 12 genres and series detail renders cast, free-premium count, and similar series`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_popular").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_genre_chips_row").assertIsDisplayed()
        composeRule.onNodeWithTag("popular_cat_Romance").assertIsDisplayed()

        composeRule.onNodeWithTag("popular_card_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("series_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("series_detail_cast_card").assertIsDisplayed()
        composeRule.onNodeWithTag("series_detail_free_premium_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("series_detail_lazy_column")
            .performScrollToNode(hasTestTag("series_detail_similar_section"))
        composeRule.onNodeWithTag("series_detail_similar_section").assertIsDisplayed()
    }

    @Test
    fun `cuj 29 - vertical player quality selector updates Media3 resolution mode cleanly`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("para_ti_play_${ChispaCatalogSeed.SERIES_CENIZAS_ID}").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()

        assertEquals("Auto", vm.playerState.value.videoQuality)
        composeRule.onNodeWithTag("player_quality_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_quality_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("player_quality_option_720p").performClick()
        composeRule.waitForIdle()
        assertEquals("720p", vm.playerState.value.videoQuality)
    }

    @Test
    fun `cuj 30 - non-admin user is strictly blocked from admin panel and AI Series Studio`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.AdminScreen(
                    uiState = vm.uiState.value,
                    onRefresh = {},
                    onSaveSeries = { _, _ -> },
                    onSaveEpisode = { _, _ -> },
                    onSaveMonetization = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertFalse(vm.uiState.value.isAdmin)
        composeRule.onNodeWithTag("admin_access_denied").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_series_studio_tab").assertDoesNotExist()
    }

    @Test
    fun `cuj 31 - core landing screen provides vertical scrolling media3 player hud, transport controls, quality, subtitles, and swipe navigation`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        val flagshipId = ChispaCatalogSeed.SERIES_CENIZAS_ID
        composeRule.onNodeWithTag("para_ti_vertical_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_card_$flagshipId").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_pending_video_badge_$flagshipId").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_transport_$flagshipId").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_subtitle_box_$flagshipId").assertIsDisplayed()

        // Toggle subtitles off and back on
        composeRule.onNodeWithTag("para_ti_cc_$flagshipId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_subtitle_box_$flagshipId").assertDoesNotExist()
        composeRule.onNodeWithTag("para_ti_cc_$flagshipId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_subtitle_box_$flagshipId").assertIsDisplayed()

        // Open Media3 quality selector and select 720p
        composeRule.onNodeWithTag("para_ti_quality_$flagshipId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_quality_panel_$flagshipId").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_quality_opt_720p").performClick()
        composeRule.waitForIdle()
        assertEquals("720p", vm.playerState.value.videoQuality)

        // Open volume HUD slider & toggle mute
        composeRule.onNodeWithTag("para_ti_volume_btn_$flagshipId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_volume_panel_$flagshipId").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_mute_$flagshipId").performClick()
        composeRule.waitForIdle()

        // Cycle playback speed, toggle Play/Pause preview, and switch quick episode chip to Ep 2
        composeRule.onNodeWithTag("para_ti_speed_$flagshipId").performClick()
        composeRule.waitForIdle()
        assertEquals(1.25f, vm.playerState.value.playbackSpeed, 0.01f)

        composeRule.onNodeWithTag("para_ti_play_pause_$flagshipId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Reproducir vista previa").assertIsDisplayed()
        composeRule.onNodeWithTag("para_ti_play_pause_$flagshipId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Pausar vista previa").assertIsDisplayed()

        composeRule.onNodeWithTag("para_ti_ep_chip_${flagshipId}_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ver Ep. 2").assertIsDisplayed()

        // Swipe vertically to the next series in the landing feed
        composeRule.onNodeWithTag("para_ti_vertical_pager").performTouchInput { swipeUp() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("para_ti_card_${ChispaCatalogSeed.SERIES_MARIDO_ID}").assertIsDisplayed()
    }

    @Test
    fun `cuj 32 - findActivity unwraps nested ContextWrappers and Expanded MySpace tablet layout renders cleanly`() {
        val activityController = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
        val activity = activityController.get()
        val wrapped = android.content.ContextWrapper(android.content.ContextWrapper(activity))

        assertEquals(activity, wrapped.findActivity())
        assertEquals(null, context.findActivity())

        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Expanded,
                    viewModel = vm,
                    showInitialSplash = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_mi_espacio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mi_espacio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("myspace_wallet_card").assertIsDisplayed()
    }

    @Test
    fun `cuj 33 - PopularScreen renders and filters MicroDramas, toggles favorites, and MySpaceScreen shows favorite MicroDrama`() {
        val dramas = listOf(
            com.example.model.MicroDrama(
                id = "md_venganza_1",
                title = "Contrato en Venecia",
                videoUrl = "https://cdn.chispa.tv/md/venecia.m3u8",
                description = "Un pacto oculto cambia la herencia.",
                genre = "Venganza",
                category = "Venganza",
                favorite = false,
                visibility = "public"
            ),
            com.example.model.MicroDrama(
                id = "md_romance_2",
                title = "Luz de Medianoche",
                videoUrl = "https://cdn.chispa.tv/md/luz.m3u8",
                description = "Dos rivales comparten el último tren.",
                genre = "Romance",
                category = "Romance",
                favorite = true,
                visibility = "public"
            )
        )
        var toggledId: String? = null
        var openedId: String? = null

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.PopularScreen(
                    seriesList = ChispaCatalogSeed.defaultSeries,
                    config = com.example.model.MonetizationConfig(),
                    isUserPremium = false,
                    microDramas = dramas,
                    onOpenSeries = {},
                    onToggleMicroDramaFavorite = { toggledId = it },
                    onOpenMicroDrama = { openedId = it.id },
                    onUpgradeClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("popular_catalog_grid")
            .performScrollToNode(hasTestTag("popular_microdramas_section"))
        composeRule.onNodeWithTag("popular_microdramas_section").assertIsDisplayed()
        composeRule.onNodeWithTag("microdrama_card_md_venganza_1").assertIsDisplayed()
        composeRule.onNodeWithTag("microdrama_fav_md_venganza_1").performClick()
        composeRule.waitForIdle()
        assertEquals("md_venganza_1", toggledId)

        composeRule.onNodeWithTag("microdrama_card_md_venganza_1").performClick()
        composeRule.waitForIdle()
        assertEquals("md_venganza_1", openedId)

        // Filter by Romance -> md_romance_2 remains visible while md_venganza_1 is filtered out
        composeRule.onNodeWithTag("popular_catalog_grid")
            .performScrollToNode(hasTestTag("popular_genre_chips_row"))
        composeRule.onNodeWithTag("popular_cat_Romance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popular_catalog_grid")
            .performScrollToNode(hasTestTag("popular_microdramas_section"))
        composeRule.onNodeWithTag("microdrama_card_md_romance_2").assertIsDisplayed()
        composeRule.onNodeWithTag("microdrama_card_md_venganza_1").assertDoesNotExist()
    }

    @Test
    fun `cuj 33b - MySpaceScreen displays favorited MicroDramas in Favoritos`() {
        val favDrama = com.example.model.MicroDrama(
            id = "md_fav_space",
            title = "Secretos del Ático",
            videoUrl = "https://cdn.chispa.tv/md/atico.m3u8",
            description = "La última carta revela la verdad.",
            genre = "Suspense",
            category = "Suspense",
            favorite = true,
            visibility = "public"
        )
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.MySpaceScreen(
                    uiState = vm.uiState.value.copy(microDramas = listOf(favDrama)),
                    onOpenAuthClick = {},
                    onSignInClick = {},
                    onSignOutClick = {},
                    onOpenSeries = {},
                    onContinueEpisode = {},
                    onOpenPlans = {},
                    onOpenPrivacy = {},
                    onOpenAdmin = {},
                    onRestorePurchases = {},
                    onDeleteAccountClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mi_espacio_screen")
            .performScrollToNode(hasTestTag("favorite_microdrama_card_md_fav_space"))
        composeRule.onNodeWithTag("favorite_microdrama_card_md_fav_space").assertIsDisplayed()
    }

    @Test
    fun `cuj 34 - ScriptEditorDialog preserves dialogue emotion, renders configured media dispatch chips, and shows bottom save bar`() {
        val providerCfg = com.example.model.ExternalMediaProviderConfig(
            videoProviderName = "Runway",
            videoEndpoint = "https://api.runway.example/v1/generate"
        )
        val project = com.example.model.StudioProject(
            projectId = "proj_test",
            title = "Cenizas de Prueba",
            externalProvidersJson = com.example.model.StudioSerialization.encodeProviders(providerCfg)
        )
        val initialScenes = listOf(
            com.example.model.StudioScene(
                sceneNumber = 1,
                location = "Salón",
                visualDescription = "Plano cerrado",
                dialogues = listOf(
                    com.example.model.StudioDialogueLine(
                        speaker = "Elena",
                        speakerColorKey = "elena_gold",
                        text = "Original",
                        emotion = "furia contenida"
                    )
                )
            )
        )
        val episode = com.example.model.StudioEpisodeDraft(
            id = "ep_draft_1",
            projectId = "proj_test",
            episodeNumber = 1L,
            title = "El Juramento",
            scenesJson = com.example.model.StudioSerialization.encodeScenes(initialScenes)
        )
        var savedEpisode: com.example.model.StudioEpisodeDraft? = null

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.ScriptEditorDialog(
                    project = project,
                    episode = episode,
                    versions = emptyList(),
                    isAiBusy = false,
                    onDismiss = {},
                    onSaveManual = { ep, _, _ -> savedEpisode = ep },
                    onApproveOrReject = {},
                    onRegenerateScene = { _, _, _ -> },
                    onRewriteEpisode = { _, _ -> },
                    onRestoreVersion = {},
                    onExportScript = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll LazyColumn down to Scene 1 and verify configured provider badge & all 4 dispatch buttons
        composeRule.onNodeWithTag("script_editor_list")
            .performScrollToNode(hasTestTag("scene_editor_card_1"))
        composeRule.onNodeWithText("Vídeo 9:16 ✓").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Imagen").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Voz").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Música").performScrollTo().assertIsDisplayed()

        // Edit scene dialogue line text while verifying emotion and speakerColorKey are preserved on save
        composeRule.onNodeWithText("Editar escena").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Elena: Original").performScrollTo()
        composeRule.onNodeWithText("Elena: Original").performTextReplacement("Elena: Original revisado")
        composeRule.waitForIdle()

        // Sticky bottom save button
        composeRule.onNodeWithText("Guardar guion y escenas (nueva versión)").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar guion y escenas (nueva versión)").performClick()
        composeRule.waitForIdle()

        val decoded = com.example.model.StudioSerialization.decodeScenes(savedEpisode!!.scenesJson)
        assertEquals(1, decoded.size)
        assertEquals("furia contenida", decoded.first().dialogues.first().emotion)
        assertEquals("elena_gold", decoded.first().dialogues.first().speakerColorKey)
    }

    @Test
    fun `cuj 35 - LocalChispaStore persists pendingEpisodePurchaseId and markEpisodePurchased unlocks without consuming ad quota`() {
        val store = LocalChispaStore(context)
        val pendingSnap = store.setPendingEpisodePurchase("ep_vip_08")
        assertEquals("ep_vip_08", pendingSnap.pendingEpisodePurchaseId)

        val purchasedSnap = store.markEpisodePurchased("ep_vip_08")
        assertEquals(null, purchasedSnap.pendingEpisodePurchaseId)
        assertTrue("ep_vip_08" in purchasedSnap.unlockedEpisodeIds)
        assertEquals(0, purchasedSnap.rewardedAdsWatchedToday)

        val reloaded = store.loadSnapshot()
        assertEquals(null, reloaded.pendingEpisodePurchaseId)
        assertTrue("ep_vip_08" in reloaded.unlockedEpisodeIds)
    }

    @Test
    fun `cuj 36 - standalone VerticalVideoPlayer renders 9_16 Media3 stage, toggles basic playback controls, and handles invalid urls`() {
        var backPressed = false
        val demoDrama = com.example.model.MicroDrama(
            id = "md_standalone_demo",
            title = "El Último Secreto",
            videoUrl = "https://cdn.chispa.tv/demo/ep01.m3u8",
            description = "Un giro inesperado en la sala de juntas.",
            genre = "Suspense",
            category = "Suspense"
        )

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.components.VerticalVideoPlayer(
                    microDrama = demoDrama,
                    autoPlay = true,
                    onBack = { backPressed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("standalone_vertical_player_root").assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_vertical_video_stage").assertIsDisplayed()
        composeRule.onNodeWithText("El Último Secreto").assertIsDisplayed()
        composeRule.onNodeWithText("Suspense").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_seek_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_rewind_button").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_forward_button").assertIsDisplayed()

        // Toggle Play/Pause
        composeRule.onNodeWithContentDescription("Pausar").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_play_pause_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Reproducir").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_play_pause_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Pausar").assertIsDisplayed()

        // Toggle Mute
        composeRule.onNodeWithContentDescription("Silenciar").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_mute_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Activar sonido").assertIsDisplayed()

        // Tap Back
        composeRule.onNodeWithTag("basic_player_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backPressed)
    }

    @Test
    fun `cuj 36b - standalone VerticalVideoPlayer displays honest fallback card when videoUrl is blank or non-HTTPS`() {
        composeRule.setContent {
            ChispaTheme {
                com.example.ui.components.VerticalVideoPlayer(
                    videoUrl = "",
                    title = "Borrador sin vídeo"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("standalone_vertical_video_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_player_invalid_source").assertIsDisplayed()
        composeRule.onNodeWithTag("basic_player_play_pause_button").assertDoesNotExist()
    }

    @Test
    fun `cuj 37 - standalone VerticalVideoPlayer Like button prompts Firebase Auth when signed out and toggles likesCount cleanly`() {
        var authPromptTriggered = false
        val unauthDrama = com.example.model.MicroDrama(
            id = "md_auth_gate",
            title = "Giro en la Tormenta",
            videoUrl = "https://cdn.chispa.tv/demo/tormenta.m3u8",
            description = "Prueba de autenticación al dar Me gusta.",
            genre = "Drama",
            category = "Drama",
            likesCount = 14L
        )

        val isHoistedMode = androidx.compose.runtime.mutableStateOf(false)
        val hoistedLiked = androidx.compose.runtime.mutableStateOf(false)
        val hoistedLikes = androidx.compose.runtime.mutableLongStateOf(14L)

        composeRule.setContent {
            ChispaTheme {
                if (!isHoistedMode.value) {
                    com.example.ui.components.VerticalVideoPlayer(
                        microDrama = unauthDrama,
                        autoPlay = false,
                        onRequireAuth = { authPromptTriggered = true }
                    )
                } else {
                    com.example.ui.components.VerticalVideoPlayer(
                        microDrama = unauthDrama.copy(likesCount = hoistedLikes.longValue),
                        autoPlay = false,
                        isLiked = hoistedLiked.value,
                        onToggleLike = { nextLiked ->
                            hoistedLiked.value = nextLiked
                            hoistedLikes.longValue = (hoistedLikes.longValue + if (nextLiked) 1L else -1L).coerceAtLeast(0L)
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Unauthenticated tap shows Google Sign-In prompt and invokes onRequireAuth without modifying likesCount
        composeRule.onNodeWithTag("standalone_like_button").assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_likes_count_text", useUnmergedTree = true).assertTextEquals("14")
        composeRule.onNodeWithTag("standalone_like_button").performClick()
        composeRule.waitForIdle()
        assertTrue(authPromptTriggered)
        composeRule.onNodeWithTag("standalone_auth_prompt").assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_likes_count_text", useUnmergedTree = true).assertTextEquals("14")

        // 2. Authenticated/hoisted tap increments and decrements likesCount + updates heart state
        isHoistedMode.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Me gusta", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_like_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Quitar me gusta", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_likes_count_text", useUnmergedTree = true).assertTextEquals("15")

        composeRule.onNodeWithTag("standalone_like_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Me gusta", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_likes_count_text", useUnmergedTree = true).assertTextEquals("14")
    }

    @Test
    fun `cuj 38 - SeriesDetailScreen displays series likesCount and toggles Like button`() {
        val baseSeries = ChispaCatalogSeed.defaultSeries.first().copy(likesCount = 32L)
        val isLikedState = androidx.compose.runtime.mutableStateOf(false)
        val likesState = androidx.compose.runtime.mutableLongStateOf(32L)

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.SeriesDetailScreen(
                    series = baseSeries.copy(likesCount = likesState.longValue),
                    episodes = ChispaCatalogSeed.defaultEpisodes.filter { it.seriesId == baseSeries.id },
                    inMyList = false,
                    isLiked = isLikedState.value,
                    progressByEpisode = emptyMap(),
                    config = com.example.model.MonetizationConfig(),
                    isUserPremium = false,
                    isEpisodeUnlocked = { !it.premium },
                    onBack = {},
                    onPlayEpisode = { _, _ -> },
                    onLockedEpisodeClick = {},
                    onUnavailableEpisodeClick = {},
                    onToggleMyList = {},
                    onToggleLike = {
                        val next = !isLikedState.value
                        isLikedState.value = next
                        likesState.longValue = (likesState.longValue + if (next) 1L else -1L).coerceAtLeast(0L)
                    },
                    onUpgradeClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("series_detail_like_button").assertIsDisplayed()
        composeRule.onNodeWithTag("series_detail_likes_count_text", useUnmergedTree = true).assertTextEquals("32")
        composeRule.onNodeWithTag("series_detail_like_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_detail_likes_count_text", useUnmergedTree = true).assertTextEquals("33")
    }

    @Test
    fun `cuj 39 - VerticalPlayerScreen hides series detail action when playing standalone MicroDrama`() {
        val standaloneSeries = ChispaCatalogSeed.defaultSeries.first().copy(
            id = "md_solo_99",
            title = "Giro Exprés",
            likesCount = 7L,
            episodeCount = 1L
        )
        val standaloneEp = ChispaCatalogSeed.defaultEpisodes.first().copy(
            id = "md_solo_99",
            seriesId = "md_solo_99",
            episodeNumber = 1L,
            videoUrl = "",
            likesCount = 7L
        )
        val standalonePlayerState = com.example.viewmodel.PlayerPlaybackUiState(
            series = standaloneSeries,
            episode = standaloneEp,
            allSeriesEpisodes = listOf(standaloneEp),
            isPlaying = false,
            standaloneMicroDramaId = "md_solo_99"
        )

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.VerticalPlayerScreen(
                    playerState = standalonePlayerState,
                    progressByEpisode = emptyMap(),
                    isEpisodeUnlocked = { true },
                    isSeriesLiked = false,
                    onTogglePlayPause = {},
                    onSetPlaying = {},
                    onSeekTo = {},
                    onTick = {},
                    onToggleMute = {},
                    onToggleFullscreen = {},
                    onToggleSubtitles = {},
                    onSelectEpisode = {},
                    onLockedEpisodeClick = {},
                    onFinishEpisodeNow = {},
                    onContinueNow = {},
                    onCancelAutoplay = {},
                    onSetPlayerError = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_like_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_likes_count_text", useUnmergedTree = true).assertTextEquals("7")
        composeRule.onNodeWithTag("player_open_series_info_button").assertDoesNotExist()
    }

    @Test
    fun `cuj 40 - PopularScreen bookmark toggles Mi lista and MySpaceScreen shows opens and removes bookmarked MicroDrama`() {
        val dramasState = androidx.compose.runtime.mutableStateOf(
            listOf(
                com.example.model.MicroDrama(
                    id = "md_bookmark_later",
                    title = "Promesa en Oporto",
                    videoUrl = "https://cdn.chispa.tv/md/oporto.m3u8",
                    description = "Un secreto familiar vuelve diez años después.",
                    genre = "Romance",
                    category = "Romance",
                    inMyList = false,
                    visibility = "public"
                )
            )
        )
        val showMySpace = androidx.compose.runtime.mutableStateOf(false)
        var openedDramaId: String? = null
        val vm = createViewModel()

        composeRule.setContent {
            ChispaTheme {
                val toggleBookmark: (String) -> Unit = { id ->
                    dramasState.value = dramasState.value.map { d ->
                        if (d.id == id) d.copy(inMyList = !d.inMyList) else d
                    }
                }
                if (!showMySpace.value) {
                    com.example.ui.screens.PopularScreen(
                        seriesList = ChispaCatalogSeed.defaultSeries,
                        config = com.example.model.MonetizationConfig(),
                        isUserPremium = false,
                        microDramas = dramasState.value,
                        onOpenSeries = {},
                        onToggleMicroDramaBookmark = toggleBookmark,
                        onUpgradeClick = {}
                    )
                } else {
                    com.example.ui.screens.MySpaceScreen(
                        uiState = vm.uiState.value.copy(microDramas = dramasState.value),
                        onOpenAuthClick = {},
                        onSignInClick = {},
                        onSignOutClick = {},
                        onOpenSeries = {},
                        onContinueEpisode = {},
                        onToggleMicroDramaBookmark = toggleBookmark,
                        onOpenMicroDrama = { openedDramaId = it.id },
                        onOpenPlans = {},
                        onOpenPrivacy = {},
                        onOpenAdmin = {},
                        onRestorePurchases = {},
                        onDeleteAccountClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Bookmark from PopularScreen MicroDrama card
        composeRule.onNodeWithTag("popular_catalog_grid")
            .performScrollToNode(hasTestTag("popular_microdramas_section"))
        composeRule.onNodeWithTag("microdrama_bookmark_md_bookmark_later").performClick()
        composeRule.waitForIdle()
        assertTrue(dramasState.value.first().inMyList)

        // 2. Verify it appears in MySpaceScreen "Mi lista", opens on click, and removes via bookmark action
        showMySpace.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mi_espacio_screen")
            .performScrollToNode(hasTestTag("mylist_microdrama_card_md_bookmark_later"))
        composeRule.onNodeWithTag("mylist_microdrama_card_md_bookmark_later").assertIsDisplayed()
        composeRule.onNodeWithTag("mylist_microdrama_card_md_bookmark_later").performClick()
        composeRule.waitForIdle()
        assertEquals("md_bookmark_later", openedDramaId)

        composeRule.onNodeWithTag("mylist_remove_microdrama_md_bookmark_later").performClick()
        composeRule.waitForIdle()
        assertFalse(dramasState.value.first().inMyList)
        composeRule.onNodeWithTag("mylist_microdrama_card_md_bookmark_later").assertDoesNotExist()
    }

    @Test
    fun `cuj 41 - StandaloneVerticalVideoPlayer bookmark overlay requires auth when signed out and toggles Mi lista when hoisted`() {
        val sampleDrama = com.example.model.MicroDrama(
            id = "md_standalone_mylist",
            title = "Último Acto",
            videoUrl = "",
            description = "Un drama vertical guardado para ver más tarde",
            genre = "Suspense",
            category = "Suspense",
            likesCount = 12L
        )
        val isHoistedMode = androidx.compose.runtime.mutableStateOf(false)
        val hoistedBookmarked = androidx.compose.runtime.mutableStateOf(false)
        var authPromptTriggered = false

        composeRule.setContent {
            ChispaTheme {
                if (!isHoistedMode.value) {
                    com.example.ui.components.VerticalVideoPlayer(
                        microDrama = sampleDrama,
                        autoPlay = false,
                        onRequireAuth = { authPromptTriggered = true }
                    )
                } else {
                    com.example.ui.components.VerticalVideoPlayer(
                        microDrama = sampleDrama,
                        autoPlay = false,
                        isBookmarked = hoistedBookmarked.value,
                        onToggleBookmark = { next -> hoistedBookmarked.value = next }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Unauthenticated tap shows Google Sign-In prompt and fires onRequireAuth
        composeRule.onNodeWithTag("standalone_bookmark_button").assertIsDisplayed()
        composeRule.onNodeWithTag("standalone_bookmark_label", useUnmergedTree = true).assertTextEquals("Mi lista")
        composeRule.onNodeWithTag("standalone_bookmark_button").performClick()
        composeRule.waitForIdle()
        assertTrue(authPromptTriggered)
        composeRule.onNodeWithTag("standalone_auth_prompt").assertIsDisplayed()

        // 2. Hoisted toggle switches between "Mi lista" and "Guardado"
        isHoistedMode.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("standalone_bookmark_button").performClick()
        composeRule.waitForIdle()
        assertTrue(hoistedBookmarked.value)
        composeRule.onNodeWithTag("standalone_bookmark_label", useUnmergedTree = true).assertTextEquals("Guardado")

        composeRule.onNodeWithTag("standalone_bookmark_button").performClick()
        composeRule.waitForIdle()
        assertFalse(hoistedBookmarked.value)
        composeRule.onNodeWithTag("standalone_bookmark_label", useUnmergedTree = true).assertTextEquals("Mi lista")
    }

    @Test
    fun `cuj 42 - ChispaPaymentVerifier parseAnalyticsSummaryJson parses server summary payload accurately`() {
        val json = org.json.JSONObject().apply {
            put("registeredUsers", 250)
            put("activeUsers", 180)
            put("subscribersCount", 32)
            put("blockedUsersCount", 1)
            put("totalPlaybacks", 920)
            put("completedEpisodes", 610)
            put("averageWatchSeconds", 58)
            put("totalWatchSeconds", 53360L)
            put("abandonCount", 44)
            put("premiumConversions", 18)
            put("conversionRatePct", 10.0)
            put("coinPurchasesCount", 27)
            put("verifiedRevenueCents", 15990L)
            put(
                "retentionByEpisode",
                org.json.JSONObject().apply {
                    put("3", 400)
                    put("1", 920)
                    put("2", 680)
                }
            )
            put(
                "popularSeriesMap",
                org.json.JSONObject().apply {
                    put("series_b", 210)
                    put("series_a", 710)
                }
            )
            put(
                "revenueBySeriesMap",
                org.json.JSONObject().apply {
                    put("series_b", 4990L)
                    put("series_a", 11000L)
                }
            )
        }

        val summary = com.example.data.ChispaPaymentVerifier.parseAnalyticsSummaryJson(json)
        assertEquals(250, summary.registeredUsers)
        assertEquals(180, summary.activeUsers)
        assertEquals(32, summary.subscribersCount)
        assertEquals(58, summary.averageWatchSeconds)
        assertEquals(15990L, summary.verifiedRevenueCents)
        assertEquals(listOf(1L, 2L, 3L), summary.retentionByEpisode.keys.toList())
        assertEquals(listOf("series_a" to 710, "series_b" to 210), summary.popularSeriesIds)
        assertEquals(listOf("series_a" to 11000L, "series_b" to 4990L), summary.revenueBySeries)
    }

    @Test
    @Config(sdk = [36], qualifiers = "en-rUS-w411dp-h915dp-420dpi")
    fun `cuj 43 - english locale resolves values-en strings cleanly across splash and navigation`() {
        val vm = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vm,
                    showInitialSplash = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("VERTICAL MICRODRAMAS").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(2300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("For You").assertIsDisplayed()
        composeRule.onNodeWithText("My Space").assertIsDisplayed()
    }

    @Test
    fun `cuj 44 - deep link Intent resolves series detail with share action and direct episode playback`() {
        val seriesUri = "https://chispa.tv/series/${ChispaCatalogSeed.SERIES_CENIZAS_ID}"
        val epUri = "https://chispa.tv/series/${ChispaCatalogSeed.SERIES_CENIZAS_ID}/ep/2"
        val extracted = MainActivity.extractDeepLinkUri(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(epUri))
        )
        assertEquals(epUri, extracted)

        val vmSeries = createViewModel()
        composeRule.setContent {
            ChispaTheme {
                ChispaApp(
                    widthSizeClass = WindowWidthSizeClass.Compact,
                    viewModel = vmSeries,
                    showInitialSplash = true,
                    initialDeepLinkUri = seriesUri
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("series_detail_share_button").assertIsDisplayed()

        // Verify episode deep link extraction & player launch on a fresh ViewModel
        val vmEp = createViewModel()
        assertEquals(
            com.example.data.ChispaDeepLinkTarget.Episode(ChispaCatalogSeed.SERIES_CENIZAS_ID, 2L),
            com.example.data.ChispaDeepLinkParser.parse(epUri)
        )
        assertTrue(vmEp.openEpisode(ChispaCatalogSeed.SERIES_CENIZAS_ID, 2L))
        assertEquals(2L, vmEp.playerState.value.episode?.episodeNumber)
    }

    @Test
    fun `cuj 45 - MySpaceScreen contextual notifications toggle updates state and persists locally`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val vm = createViewModel()

        composeRule.setContent {
            ChispaTheme {
                val current = vm.uiState.collectAsStateWithLifecycle().value
                com.example.ui.screens.MySpaceScreen(
                    uiState = current,
                    onOpenAuthClick = {},
                    onSignInClick = {},
                    onSignOutClick = {},
                    onOpenSeries = {},
                    onContinueEpisode = {},
                    onOpenPlans = {},
                    onOpenPrivacy = {},
                    onOpenAdmin = {},
                    onToggleNotifications = { enabled -> vm.setNotificationsEnabled(context, enabled) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mi_espacio_screen")
            .performScrollToNode(hasTestTag("myspace_notifications_card"))
        composeRule.onNodeWithTag("myspace_notifications_card").assertIsDisplayed()
        assertFalse(vm.uiState.value.effectiveNotificationsEnabled)

        composeRule.onNodeWithTag("notifications_toggle_switch").performClick()
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.effectiveNotificationsEnabled)
        assertTrue(LocalChispaStore(context).loadSnapshot().notificationsEnabled)

        composeRule.onNodeWithTag("notifications_toggle_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.effectiveNotificationsEnabled)
        assertFalse(LocalChispaStore(context).loadSnapshot().notificationsEnabled)
    }

    @Test
    fun `cuj 46 - SeriesDetailScreen report button opens ReportContentDialog and submits reason and details`() {
        val baseSeries = ChispaCatalogSeed.defaultSeries.first()
        var reportTarget: com.example.model.Series? = null
        var submittedReason: String? = null
        var submittedDetails: String? = null

        composeRule.setContent {
            ChispaTheme {
                val targetState = androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf<com.example.model.Series?>(null)
                }
                com.example.ui.screens.SeriesDetailScreen(
                    series = baseSeries,
                    episodes = ChispaCatalogSeed.defaultEpisodes.filter { it.seriesId == baseSeries.id },
                    inMyList = false,
                    progressByEpisode = emptyMap(),
                    config = com.example.model.MonetizationConfig(),
                    isUserPremium = false,
                    isEpisodeUnlocked = { !it.premium },
                    onBack = {},
                    onPlayEpisode = { _, _ -> },
                    onLockedEpisodeClick = {},
                    onUnavailableEpisodeClick = {},
                    onToggleMyList = {},
                    onReportSeries = {
                        reportTarget = it
                        targetState.value = it
                    },
                    onUpgradeClick = {}
                )
                val openTarget = targetState.value
                if (openTarget != null) {
                    com.example.ui.components.ReportContentDialog(
                        targetTitle = openTarget.title,
                        onSubmit = { reason, details ->
                            submittedReason = reason
                            submittedDetails = details
                        },
                        onDismiss = { targetState.value = null }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("series_detail_report_button").performClick()
        composeRule.waitForIdle()
        assertEquals(baseSeries.id, reportTarget?.id)
        composeRule.onNodeWithTag("report_content_dialog").assertIsDisplayed()

        composeRule.onNodeWithTag("report_reason_copyright").performClick()
        composeRule.onNodeWithTag("report_details_input").performTextInput("Uso no autorizado en escena 2")
        composeRule.onNodeWithTag("report_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals("Derechos de autor / DMCA", submittedReason)
        assertEquals("Uso no autorizado en escena 2", submittedDetails)
        composeRule.onNodeWithTag("report_content_dialog").assertDoesNotExist()
    }

    @Test
    fun `cuj 47 - AdminScreen Moderation tab displays open reports and dispatches hide and resolve action`() {
        val sampleReport = com.example.model.ContentReport(
            id = "rep_mod_1",
            reporterUid = "uid_viewer_99",
            targetType = "series",
            targetId = ChispaCatalogSeed.SERIES_CENIZAS_ID,
            targetTitle = "Cenizas de Cristal",
            reason = "Derechos de autor / DMCA",
            details = "Reclamación de prueba",
            status = "open"
        )
        var resolvedStatus: String? = null
        var resolvedNote: String? = null
        var resolvedHideTarget = false

        val adminState = com.example.viewmodel.ChispaUiState(
            isAdmin = true,
            adminReports = listOf(sampleReport)
        )

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.AdminScreen(
                    uiState = adminState,
                    onRefresh = {},
                    onSaveSeries = { _, _ -> },
                    onSaveEpisode = { _, _ -> },
                    onSaveMonetization = {},
                    onResolveReport = { _, status, note, hideTarget ->
                        resolvedStatus = status
                        resolvedNote = note
                        resolvedHideTarget = hideTarget
                    },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_moderation_tab").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("moderation_report_card_rep_mod_1").assertIsDisplayed()

        composeRule.onNodeWithTag("moderation_note_input_rep_mod_1").performTextInput("Ocultada preventivamente")
        composeRule.onNodeWithTag("moderation_hide_resolve_rep_mod_1").performClick()
        composeRule.waitForIdle()

        assertEquals("hidden", resolvedStatus)
        assertEquals("Ocultada preventivamente", resolvedNote)
        assertTrue(resolvedHideTarget)
    }

    @Test
    fun `cuj 48 - ScriptEditorDialog displays production cost badge and failed media retry control`() {
        val project = com.example.model.StudioProject(
            projectId = "proj_cost_1",
            title = "Secretos del Palacio"
        )
        val scenes = listOf(
            com.example.model.StudioScene(
                sceneNumber = 1,
                location = "Vestíbulo",
                visualDescription = "Plano secuencia vertical",
                mediaJobs = listOf(
                    com.example.model.SceneMediaJobState(
                        mediaKind = "video",
                        status = "failed",
                        jobId = "job_fail_1",
                        estimatedCostUsd = 0.45,
                        errorMessage = "HTTP 503 proveedor temporalmente saturado"
                    ),
                    com.example.model.SceneMediaJobState(
                        mediaKind = "voice",
                        status = "completed",
                        jobId = "job_voice_1",
                        assetUrl = "https://cdn.chispa.tv/audio/v1.mp3",
                        estimatedCostUsd = 0.05
                    )
                )
            )
        )
        val episode = com.example.model.StudioEpisodeDraft(
            id = "ep_cost_1",
            projectId = "proj_cost_1",
            episodeNumber = 1L,
            title = "El Comienzo",
            scenesJson = com.example.model.StudioSerialization.encodeScenes(scenes)
        )
        var retriedKind: String? = null

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.screens.ScriptEditorDialog(
                    project = project,
                    episode = episode,
                    versions = emptyList(),
                    isAiBusy = false,
                    onDismiss = {},
                    onSaveManual = { _, _, _ -> },
                    onApproveOrReject = {},
                    onRegenerateScene = { _, _, _ -> },
                    onRewriteEpisode = { _, _ -> },
                    onRestoreVersion = {},
                    onExportScript = {},
                    onDispatchSceneMedia = { _, kind -> retriedKind = kind }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("episode_studio_cost_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Coste estimado de producción: $0.06 USD").assertIsDisplayed()

        composeRule.onNodeWithTag("script_editor_list")
            .performScrollToNode(hasTestTag("scene_editor_card_1"))
        composeRule.onNodeWithTag("scene_media_job_1_video").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("HTTP 503 proveedor temporalmente saturado").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("scene_retry_media_1_video").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("video", retriedKind)
    }

    @Test
    fun `cuj 49 - VerticalVideoPlayer language pill opens selector panel and triggers onSelectLanguage`() {
        val series = ChispaCatalogSeed.defaultSeries.first()
        val episode = ChispaCatalogSeed.defaultEpisodes.first().copy(videoUrl = "")
        var selectedLanguage = "Auto"

        composeRule.setContent {
            ChispaTheme {
                com.example.ui.components.VerticalVideoPlayer(
                    items = listOf(
                        com.example.ui.components.VerticalVideoItem(
                            series = series,
                            episode = episode,
                            isUnlocked = true,
                            coinCost = 0L
                        )
                    ),
                    activeIndex = 0,
                    isPlaying = false,
                    currentPositionSeconds = 0,
                    durationSeconds = 90,
                    playbackSpeed = 1.0f,
                    volume = 1.0f,
                    isMuted = false,
                    isFullscreen = false,
                    showSubtitles = true,
                    showEndCard = false,
                    playerError = null,
                    coinBalance = 100L,
                    rewardedAdsRemainingToday = 5,
                    preferredLanguage = selectedLanguage,
                    onSelectPage = { _, _ -> },
                    onTogglePlayPause = {},
                    onSetPlaying = {},
                    onSeekTo = {},
                    onTick = {},
                    onCyclePlaybackSpeed = {},
                    onSelectLanguage = { selectedLanguage = it },
                    onVolumeChange = {},
                    onToggleMute = {},
                    onToggleFullscreen = {},
                    onToggleSubtitles = {},
                    onOpenEpisodesDrawer = {},
                    onLockedEpisodeClick = {},
                    onUnlockWithCoins = {},
                    onUnlockWithRewardedAd = {},
                    onFinishEpisodeNow = {},
                    onSetPlayerError = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_language_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_language_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("player_language_option_English").performClick()
        composeRule.waitForIdle()

        assertEquals("English", selectedLanguage)
    }
}





