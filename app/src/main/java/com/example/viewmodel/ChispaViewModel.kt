package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AdBannerPayload
import com.example.data.AdDisplayRequest
import com.example.data.AdEngine
import com.example.data.AdPlacement
import com.example.data.AdTestMetrics
import com.example.data.AuthManager
import com.example.data.AuthResult
import com.example.data.BackendVerifyResult
import com.example.R
import com.example.data.ChispaAdMobController
import com.example.data.ChispaBillingManager
import com.example.data.ChispaCatalogSeed
import com.example.data.ChispaDeepLinkParser
import com.example.data.ChispaNotifications
import com.example.data.ChispaPaymentVerifier
import com.example.data.ChispaRepository
import com.example.data.ChispaTelemetry
import com.example.data.LocalChispaSnapshot
import com.example.data.LocalChispaStore
import com.example.data.MicroDramaRepository
import com.example.data.PlayBillingEvent
import com.example.data.PlayProductOffer
import com.example.data.findActivity
import android.content.Intent
import com.example.model.AnalyticsSummary
import com.example.model.ChispaCdnValidator
import com.example.model.ChispaCoinEconomy
import com.example.model.ContinueWatchingEntry
import com.example.model.Episode
import com.example.model.MicroDrama
import com.example.model.MonetizationConfig
import com.example.model.PaymentRecord
import com.example.model.SearchResults
import com.example.model.Series
import com.example.model.Subscription
import com.example.model.UserProfile
import com.example.model.UserWallet
import com.example.model.WatchHistoryItem
import com.example.model.WatchProgress
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import com.example.data.ChispaAiGenerator
import com.example.data.ChispaStudioRepository
import com.example.model.AdminActivityLog
import com.example.model.CHISPA_CATALOG_GENRES
import com.example.model.ContentReport
import com.example.model.ExternalMediaProviderConfig
import com.example.model.SceneMediaJobState
import com.example.model.ScriptVersionRecord
import com.example.model.SeriesBible
import com.example.model.StudioBrief
import com.example.model.StudioCostCatalog
import com.example.model.StudioEpisodeDraft
import com.example.model.StudioProject
import com.example.model.StudioSerialization
import com.example.model.StudioWorkflowStatus
import com.example.model.UiState
import org.json.JSONObject

data class ChispaUiState(
    val currentUserId: String? = null,
    val currentUserEmail: String? = null,
    val currentUserName: String? = null,
    val currentUserPhotoUrl: String? = null,
    val isAdmin: Boolean = false,
    val isAuthBusy: Boolean = false,
    val authMessage: String? = null,
    val series: List<Series> = ChispaCatalogSeed.defaultSeries,
    val episodes: List<Episode> = ChispaCatalogSeed.defaultEpisodes,
    val microDramas: List<MicroDrama> = emptyList(),
    val userProfile: UserProfile? = null,
    val myListIds: Set<String> = emptySet(),
    val myListMicroDramaIds: Set<String> = emptySet(),
    val likedSeriesIds: Set<String> = emptySet(),
    val likedMicroDramaIds: Set<String> = emptySet(),
    val userWallet: UserWallet? = null,
    val progressByEpisode: Map<String, WatchProgress> = emptyMap(),
    val watchHistory: List<WatchHistoryItem> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val verifiedPayments: List<PaymentRecord> = emptyList(),
    val playProductOffers: Map<String, PlayProductOffer> = emptyMap(),
    val monetizationConfig: MonetizationConfig = MonetizationConfig(),
    val localSnapshot: LocalChispaSnapshot = LocalChispaSnapshot(),
    val searchQuery: String = "",
    val activeAd: AdDisplayRequest? = null,
    val adTestMetrics: AdTestMetrics = AdTestMetrics(),
    val pendingBannerMessage: String? = null,
    val statusSnackbar: String? = null,
    val adminUsers: List<UserProfile> = emptyList(),
    val adminPayments: List<PaymentRecord> = emptyList(),
    val adminAnalytics: AnalyticsSummary? = null,
    val adminActivityLogs: List<AdminActivityLog> = emptyList(),
    val adminReports: List<ContentReport> = emptyList(),
    val studioProjects: List<StudioProject> = emptyList(),
    val studioEpisodesByProject: Map<String, List<StudioEpisodeDraft>> = emptyMap(),
    val scriptVersions: List<ScriptVersionRecord> = emptyList(),
    val aiStudioState: UiState<String> = UiState.Success(""),
    val allCatalogGenres: List<String> = CHISPA_CATALOG_GENRES,
    val isAdminLoading: Boolean = false,
    val isLoadingMoreCatalog: Boolean = false,
    val hasMoreSeries: Boolean = false,
    val hasMoreMicroDramas: Boolean = false,
    val adminError: String? = null,
    val cloudSyncError: String? = null
) {
    val hasActivePremiumSubscription: Boolean
        get() = subscriptions.any { it.status == "active" }

    val hasPendingPaymentVerification: Boolean
        get() = subscriptions.any { it.status == "pending_webhook" } ||
            verifiedPayments.any { it.status == "pending_verification" }

    val effectiveCoinBalance: Long
        get() = userWallet?.coinBalance ?: localSnapshot.coinBalance

    val effectiveCheckInStreak: Int
        get() = (userWallet?.checkInStreak?.toInt() ?: localSnapshot.checkInStreak)

    val effectiveLastCheckInDate: String
        get() = userWallet?.lastCheckInDate?.ifBlank { localSnapshot.lastCheckInDate } ?: localSnapshot.lastCheckInDate

    val canClaimDailyCheckIn: Boolean
        get() = effectiveLastCheckInDate != LocalChispaStore.currentUtcDate()

    val effectiveNotificationsEnabled: Boolean
        get() = userProfile?.notificationsOptIn ?: localSnapshot.notificationsEnabled

    val rewardedAdsWatchedToday: Int
        get() {
            val today = LocalChispaStore.currentUtcDate()
            val localWatched = if (localSnapshot.rewardedAdsWatchedDate == today) {
                localSnapshot.rewardedAdsWatchedToday
            } else {
                0
            }
            val cloudWatched = userWallet?.let { wallet ->
                if (wallet.rewardedAdsWatchedDate == today) wallet.rewardedAdsWatchedToday.toInt() else 0
            } ?: 0
            return maxOf(localWatched, cloudWatched).coerceAtLeast(0)
        }

    val rewardedAdsRemainingToday: Int
        get() = (monetizationConfig.dailyRewardedAdLimit.toInt().coerceAtLeast(1) - rewardedAdsWatchedToday)
            .coerceAtLeast(0)

    val isDailyRewardedCapReached: Boolean
        get() = rewardedAdsRemainingToday <= 0

    val publicSeries: List<Series>
        get() = series.filter { it.visibility == "public" }.sortedBy { it.featuredRank }

    val popularSeries: List<Series>
        get() = publicSeries.sortedByDescending { it.popularityScore }

    val recentReleases: List<Pair<Series, Episode>>
        get() {
            val seriesMap = publicSeries.associateBy { it.id }
            return episodes
                .filter { it.visibility == "public" && it.status != "draft" }
                .mapNotNull { ep -> seriesMap[ep.seriesId]?.let { s -> s to ep } }
                .sortedByDescending { it.second.episodeNumber }
        }

    val continueWatching: List<ContinueWatchingEntry>
        get() {
            val seriesMap = publicSeries.associateBy { it.id }
            val epMap = episodes.associateBy { it.id }
            return progressByEpisode.values
                .filter { !it.completed && it.progressSeconds > 0L }
                .groupBy { it.seriesId }
                .mapNotNull { (seriesId, list) ->
                    val latest = list.maxByOrNull { it.updatedAt?.seconds ?: it.episodeNumber } ?: return@mapNotNull null
                    val s = seriesMap[seriesId] ?: return@mapNotNull null
                    val ep = epMap[latest.episodeId] ?: return@mapNotNull null
                    ContinueWatchingEntry(s, ep, latest)
                }
        }

    val myListSeries: List<Series>
        get() = publicSeries.filter { it.id in myListIds }

    val myListMicroDramas: List<MicroDrama>
        get() = microDramas.filter { it.inMyList || it.id in myListMicroDramaIds }

    val likedSeries: List<Series>
        get() = publicSeries.filter { it.id in likedSeriesIds }

    val recommendedSeries: List<Series>
        get() {
            val affinitySeriesIds = likedSeriesIds + myListIds + watchHistory.map { it.seriesId }
            val preferredGenres = publicSeries
                .filter { it.id in affinitySeriesIds }
                .flatMap { it.tags + it.category }
                .map { it.lowercase() }
                .toSet()

            return publicSeries.sortedByDescending { s ->
                val genreHits = (s.tags + s.category).count { it.lowercase() in preferredGenres }
                (genreHits * 10_000L) + s.popularityScore
            }
        }

    val aiBusy: Boolean
        get() = aiStudioState is UiState.Loading

    val aiError: String?
        get() = (aiStudioState as? UiState.Error)?.message

    val isAccountBlocked: Boolean
        get() = userProfile?.blocked == true

    fun effectiveCoinCost(episode: Episode): Long =
        if (episode.coinCost > 0L) episode.coinCost else monetizationConfig.defaultEpisodeCoinCost

    fun isEpisodeUnlocked(episode: Episode): Boolean {
        if (!episode.premium) return true
        if (hasActivePremiumSubscription) return true
        if (verifiedPayments.any { it.status == "verified" && it.itemType == "episode" && it.itemId == episode.id }) {
            return true
        }
        if (episode.id in localSnapshot.unlockedEpisodeIds) return true
        if (episode.id in localSnapshot.unlockedWithCoinsEpisodeIds) return true
        if (userWallet?.unlockedEpisodeIds?.contains(episode.id) == true) return true
        return false
    }
}

data class PlayerPlaybackUiState(
    val series: Series? = null,
    val episode: Episode? = null,
    val allSeriesEpisodes: List<Episode> = emptyList(),
    val isPlaying: Boolean = false,
    val currentPositionSeconds: Int = 0,
    val durationSeconds: Int = 90,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val isFullscreen: Boolean = false,
    val showSubtitles: Boolean = true,
    val videoQuality: String = "Auto",
    val preferredLanguage: String = "Auto",
    val isPreviewMode: Boolean = false,
    val showEndCard: Boolean = false,
    val isSeriesFinale: Boolean = false,
    val countdownSeconds: Int = 3,
    val autoplayCancelled: Boolean = false,
    val nextEpisode: Episode? = null,
    val playerError: String? = null,
    val standaloneMicroDramaId: String? = null
)

class ChispaViewModel(
    private val localStore: LocalChispaStore,
    private val repository: ChispaRepository,
    initialUser: FirebaseUser? = Firebase.auth.currentUser,
    private val studioRepository: ChispaStudioRepository? = null,
    private val aiGenerator: ChispaAiGenerator? = null,
    private val microDramaRepository: MicroDramaRepository? = null
) : ViewModel() {

    private val adEngine = AdEngine()
    private var billingManager: ChispaBillingManager? = null
    private val _uiState = MutableStateFlow(ChispaUiState())
    val uiState: StateFlow<ChispaUiState> = _uiState.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerPlaybackUiState())
    val playerState: StateFlow<PlayerPlaybackUiState> = _playerState.asStateFlow()

    private var cloudSyncJobs: List<Job> = emptyList()
    private var countdownJob: Job? = null
    private var seriesPageCursor: DocumentSnapshot? = null
    private var microDramaPageCursor: DocumentSnapshot? = null

    val searchResults: StateFlow<SearchResults> = _uiState
        .combine(MutableStateFlow(Unit)) { state, _ ->
            computeSearchResults(state.searchQuery, state.publicSeries, state.episodes)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SearchResults())

    init {
        val snap = localStore.loadSnapshot()
        adEngine.syncActionCount(snap.adActionCount)
        applyLocalSnapshot(snap)
        refreshAdMetrics()
        if (initialUser != null) {
            onUserAuthenticated(initialUser)
        }
    }

    private fun refreshAdMetrics() {
        _uiState.update { state ->
            state.copy(adTestMetrics = adEngine.getMetrics(state.monetizationConfig))
        }
    }

    fun onAuthUserChanged(user: FirebaseUser?) {
        val currentUid = _uiState.value.currentUserId
        if (user == null && currentUid != null) {
            stopCloudListeners()
            val localSnap = localStore.loadSnapshot()
            _uiState.update {
                it.copy(
                    currentUserId = null,
                    currentUserEmail = null,
                    currentUserName = null,
                    currentUserPhotoUrl = null,
                    isAdmin = false,
                    userProfile = null,
                    userWallet = null,
                    subscriptions = emptyList(),
                    verifiedPayments = emptyList(),
                    adminUsers = emptyList(),
                    adminPayments = emptyList(),
                    adminAnalytics = null,
                    adminActivityLogs = emptyList(),
                    studioProjects = emptyList(),
                    studioEpisodesByProject = emptyMap(),
                    scriptVersions = emptyList(),
                    microDramas = emptyList(),
                    myListMicroDramaIds = emptySet(),
                    likedMicroDramaIds = emptySet(),
                    cloudSyncError = null
                )
            }
            applyLocalSnapshot(localSnap)
        } else if (user != null && user.uid != currentUid) {
            onUserAuthenticated(user)
        }
    }

    private fun onUserAuthenticated(user: FirebaseUser) {
        stopCloudListeners()
        _uiState.update {
            it.copy(
                currentUserId = user.uid,
                currentUserEmail = user.email,
                currentUserName = user.displayName ?: "Usuario CHISPA",
                currentUserPhotoUrl = user.photoUrl?.toString(),
                cloudSyncError = null
            )
        }

        viewModelScope.launch {
            val isAdmin = repository.checkIsAdmin(user)
            _uiState.update { it.copy(isAdmin = isAdmin) }
            val localSnap = localStore.loadSnapshot()
            repository.ensureUserProfileAndSync(user, localSnap, isAdmin)
                .onFailure { err ->
                    _uiState.update { it.copy(cloudSyncError = err.localizedMessage) }
                }
            startCloudListeners(user.uid, isAdmin)
        }
    }

    private fun startCloudListeners(uid: String, isAdmin: Boolean) {
        stopCloudListeners()
        val seriesFlow = if (isAdmin) repository.observeAllSeriesAsAdmin() else repository.observePublicSeries()
        val episodesFlow = if (isAdmin) repository.observeAllEpisodesAsAdmin() else repository.observePublicEpisodes()

        val j1 = viewModelScope.launch {
            seriesFlow
                .catch { handleStreamError("series", it) }
                .collect { cloudSeries ->
                    if (cloudSeries.isNotEmpty()) {
                        _uiState.update { it.copy(series = cloudSeries) }
                    }
                }
        }
        val j2 = viewModelScope.launch {
            episodesFlow
                .catch { handleStreamError("episodes", it) }
                .collect { cloudEpisodes ->
                    if (cloudEpisodes.isNotEmpty()) {
                        _uiState.update { it.copy(episodes = cloudEpisodes) }
                    }
                }
        }
        val j3 = viewModelScope.launch {
            repository.observeUserProfile(uid)
                .catch { handleStreamError("profile", it) }
                .collect { profile ->
                    _uiState.update { it.copy(userProfile = profile) }
                }
        }
        val j4 = viewModelScope.launch {
            repository.observeUserList(uid)
                .catch { handleStreamError("user_list", it) }
                .collect { list ->
                    val merged = list.map { it.seriesId }.toSet() + localStore.loadSnapshot().myListSeriesIds
                    _uiState.update { it.copy(myListIds = merged) }
                }
        }
        val j5 = viewModelScope.launch {
            repository.observeWatchProgress(uid)
                .catch { handleStreamError("watch_progress", it) }
                .collect { items ->
                    val map = items.associateBy { it.episodeId }
                    _uiState.update { state ->
                        val merged = state.progressByEpisode.toMutableMap()
                        map.forEach { (k, v) ->
                            val existing = merged[k]
                            if (existing == null || v.progressSeconds >= existing.progressSeconds || v.completed) {
                                merged[k] = v
                            }
                        }
                        state.copy(progressByEpisode = merged)
                    }
                }
        }
        val j6 = viewModelScope.launch {
            repository.observeWatchHistory(uid)
                .catch { handleStreamError("watch_history", it) }
                .collect { items ->
                    if (items.isNotEmpty()) {
                        _uiState.update { state ->
                            state.copy(watchHistory = items.sortedByDescending { it.watchedAt?.seconds ?: 0L })
                        }
                    }
                }
        }
        val j7 = viewModelScope.launch {
            repository.observeUserSubscriptions(uid)
                .catch { handleStreamError("subscriptions", it) }
                .collect { subs ->
                    _uiState.update { it.copy(subscriptions = subs) }
                }
        }
        val j8 = viewModelScope.launch {
            repository.observeUserPayments(uid)
                .catch { handleStreamError("payments", it) }
                .collect { payments ->
                    _uiState.update { it.copy(verifiedPayments = payments) }
                }
        }
        val j9 = viewModelScope.launch {
            repository.observeMonetizationConfig()
                .catch { handleStreamError("monetization", it) }
                .collect { cfg ->
                    if (cfg != null) {
                        _uiState.update {
                            it.copy(
                                monetizationConfig = cfg,
                                adTestMetrics = adEngine.getMetrics(cfg)
                            )
                        }
                    }
                }
        }
        val j10 = viewModelScope.launch {
            repository.observeUserLikes(uid)
                .catch { handleStreamError("user_likes", it) }
                .collect { items ->
                    val merged = items.map { it.seriesId }.toSet() + localStore.loadSnapshot().likedSeriesIds
                    _uiState.update { it.copy(likedSeriesIds = merged) }
                }
        }
        val j11 = viewModelScope.launch {
            repository.observeUserWallet(uid)
                .catch { handleStreamError("wallet", it) }
                .collect { wallet ->
                    _uiState.update { it.copy(userWallet = wallet) }
                }
        }
        val extraJobs = mutableListOf<Job>()
        if (microDramaRepository != null) {
            extraJobs += viewModelScope.launch {
                microDramaRepository.observeMicroDramas()
                    .catch { handleStreamError("microdramas", it) }
                    .collect { dramas ->
                        _uiState.update { it.copy(microDramas = dramas) }
                    }
            }
            extraJobs += viewModelScope.launch {
                microDramaRepository.observeUserLikedMicroDramaIds()
                    .catch { handleStreamError("microdrama_likes", it) }
                    .collect { likedIds ->
                        _uiState.update { it.copy(likedMicroDramaIds = likedIds) }
                    }
            }
            extraJobs += viewModelScope.launch {
                microDramaRepository.observeMyListMicroDramaIds()
                    .catch { handleStreamError("my_list_microdramas", it) }
                    .collect { myListIds ->
                        _uiState.update { it.copy(myListMicroDramaIds = myListIds) }
                    }
            }
        }
        if (isAdmin && studioRepository != null) {
            extraJobs += viewModelScope.launch {
                studioRepository.observeStudioProjects()
                    .catch { handleStreamError("studio_projects", it) }
                    .collect { projects ->
                        _uiState.update { it.copy(studioProjects = projects) }
                    }
            }
        }
        cloudSyncJobs = listOf(j1, j2, j3, j4, j5, j6, j7, j8, j9, j10, j11) + extraJobs
    }

    private var studioEpisodesJobs: MutableMap<String, Job> = mutableMapOf()

    private fun stopCloudListeners() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs = emptyList()
        studioEpisodesJobs.values.forEach { it.cancel() }
        studioEpisodesJobs.clear()
    }

    private fun handleStreamError(tag: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w("ChispaVM", "Stream error [$tag]: ${root.message}", root)
        ChispaTelemetry.recordNonFatal("firestore_stream_$tag", root.message ?: "Stream failure", root)
    }

    private fun applyLocalSnapshot(snap: LocalChispaSnapshot) {
        val progressMap = snap.watchProgress.mapValues { (_, p) ->
            WatchProgress(
                id = p.episodeId,
                userId = "local",
                seriesId = p.seriesId,
                episodeId = p.episodeId,
                episodeNumber = p.episodeNumber,
                progressSeconds = p.progressSeconds,
                durationSeconds = p.durationSeconds,
                completed = p.completed,
                updatedAt = Timestamp(p.updatedAtMillis / 1000L, 0)
            )
        }
        val historyList = snap.watchHistory.map { h ->
            WatchHistoryItem(
                id = h.episodeId,
                userId = "local",
                seriesId = h.seriesId,
                episodeId = h.episodeId,
                episodeNumber = h.episodeNumber,
                seriesTitle = h.seriesTitle,
                episodeTitle = h.episodeTitle,
                watchedAt = Timestamp(h.watchedAtMillis / 1000L, 0)
            )
        }
        adEngine.setPersonalizedAdsAllowed(snap.gdprConsent && snap.analyticsOptIn)
        _uiState.update {
            it.copy(
                localSnapshot = snap,
                myListIds = snap.myListSeriesIds.toSet() + it.myListIds,
                likedSeriesIds = snap.likedSeriesIds.toSet() + it.likedSeriesIds,
                progressByEpisode = progressMap,
                watchHistory = historyList,
                adTestMetrics = adEngine.getMetrics(it.monetizationConfig)
            )
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_uiState.value.isAuthBusy) return
        _uiState.update { it.copy(isAuthBusy = true, authMessage = null) }
        viewModelScope.launch {
            when (val res = AuthManager.signInWithGoogleInteractive(context)) {
                is AuthResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isAuthBusy = false,
                            authMessage = "Sesión iniciada como ${res.user.displayName ?: res.user.email}"
                        )
                    }
                    onAuthUserChanged(res.user)
                }
                is AuthResult.Cancelled -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authMessage = "Inicio de sesión cancelado.")
                    }
                }
                is AuthResult.Error -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authMessage = res.message)
                    }
                }
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            AuthManager.signOut(context) {
                stopCloudListeners()
            }
            onAuthUserChanged(null)
            _uiState.update { it.copy(statusSnackbar = "Sesión cerrada. Modo local chispa_v1 activo.") }
        }
    }

    fun deleteUserAccount(context: Context, onDeleted: () -> Unit = {}) {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            val emptySnap = localStore.clearAllLocalData()
            adEngine.syncActionCount(0)
            _uiState.update {
                ChispaUiState(
                    series = it.series,
                    episodes = it.episodes,
                    monetizationConfig = it.monetizationConfig,
                    localSnapshot = emptySnap,
                    statusSnackbar = "Datos locales eliminados de este dispositivo."
                )
            }
            onDeleted()
            return
        }
        if (_uiState.value.isAuthBusy) return
        _uiState.update { it.copy(isAuthBusy = true) }
        viewModelScope.launch {
            stopCloudListeners()
            val result = repository.deleteAccountAndUserData(currentUser)
            if (result.isSuccess) {
                AuthManager.signOut(context) {}
                val emptySnap = localStore.clearAllLocalData()
                adEngine.syncActionCount(0)
                _uiState.update {
                    ChispaUiState(
                        series = it.series,
                        episodes = it.episodes,
                        monetizationConfig = it.monetizationConfig,
                        localSnapshot = emptySnap,
                        statusSnackbar = "Cuenta y datos personales eliminados correctamente."
                    )
                }
                onDeleted()
            } else {
                startCloudListeners(currentUser.uid, _uiState.value.isAdmin)
                _uiState.update {
                    it.copy(
                        isAuthBusy = false,
                        statusSnackbar = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo eliminar la cuenta. Vuelve a iniciar sesión e inténtalo de nuevo."
                    )
                }
            }
        }
    }

    fun registerCountableAction(actionId: String) {
        val state = _uiState.value
        val adReq = adEngine.registerCountableAction(
            actionId = actionId,
            config = state.monetizationConfig,
            isUserPremium = state.hasActivePremiumSubscription
        )
        val snap = localStore.saveAdActionCount(adEngine.countableActions)
        _uiState.update {
            it.copy(
                localSnapshot = snap,
                activeAd = adReq ?: it.activeAd,
                adTestMetrics = adEngine.getMetrics(it.monetizationConfig)
            )
        }
    }

    fun onSeriesOpened(seriesId: String) {
        val state = _uiState.value
        val switchAd = adEngine.onSeriesSelected(
            seriesId = seriesId,
            config = state.monetizationConfig,
            isUserPremium = state.hasActivePremiumSubscription
        )
        if (switchAd != null) {
            _uiState.update {
                it.copy(
                    activeAd = switchAd,
                    adTestMetrics = adEngine.getMetrics(it.monetizationConfig)
                )
            }
        } else {
            registerCountableAction("open_series_$seriesId")
        }
    }

    fun dismissAd() {
        _uiState.update { it.copy(activeAd = null) }
    }

    fun getAdBanner(placementId: String): AdBannerPayload {
        return adEngine.getBannerForPlacement(placementId, _uiState.value.monetizationConfig)
    }

    fun onBannerDisplayed(placementId: String) {
        adEngine.recordBannerDisplayed(
            placementId = placementId,
            isUserPremium = _uiState.value.hasActivePremiumSubscription
        )
        refreshAdMetrics()
    }

    fun toggleMyList(seriesId: String) {
        if (_uiState.value.isAccountBlocked) {
            _uiState.update { it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.") }
            return
        }
        registerCountableAction("toggle_list_$seriesId")
        val uid = _uiState.value.currentUserId
        val wasInList = seriesId in _uiState.value.myListIds
        val snap = localStore.toggleMyList(seriesId)
        _uiState.update {
            it.copy(
                localSnapshot = snap,
                myListIds = if (wasInList) it.myListIds - seriesId else it.myListIds + seriesId,
                statusSnackbar = if (wasInList) "Eliminada de Mi lista" else "Añadida a Mi lista"
            )
        }
        if (uid != null) {
            viewModelScope.launch {
                repository.toggleUserList(uid, seriesId, add = !wasInList)
            }
        }
    }

    fun toggleSeriesLike(seriesId: String) {
        if (_uiState.value.isAccountBlocked) {
            _uiState.update { it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.") }
            return
        }
        registerCountableAction("like_series_$seriesId")
        val uid = _uiState.value.currentUserId
        val wasLiked = seriesId in _uiState.value.likedSeriesIds
        val nextLiked = !wasLiked
        val delta = if (nextLiked) 1L else -1L
        val snap = localStore.toggleLikeSeries(seriesId)
        _uiState.update { state ->
            state.copy(
                localSnapshot = snap,
                likedSeriesIds = if (wasLiked) state.likedSeriesIds - seriesId else state.likedSeriesIds + seriesId,
                series = state.series.map { s ->
                    if (s.id == seriesId) s.copy(likesCount = (s.likesCount + delta).coerceAtLeast(0L)) else s
                }
            )
        }
        _playerState.update { pState ->
            val currentSeries = pState.series
            if (currentSeries != null && currentSeries.id == seriesId) {
                pState.copy(series = currentSeries.copy(likesCount = (currentSeries.likesCount + delta).coerceAtLeast(0L)))
            } else {
                pState
            }
        }
        if (uid != null) {
            viewModelScope.launch {
                repository.toggleUserLike(uid, seriesId, liked = nextLiked)
                    .onFailure { err ->
                        val rollbackSnap = localStore.toggleLikeSeries(seriesId)
                        _uiState.update { state ->
                            state.copy(
                                localSnapshot = rollbackSnap,
                                likedSeriesIds = if (wasLiked) state.likedSeriesIds + seriesId else state.likedSeriesIds - seriesId,
                                series = state.series.map { s ->
                                    if (s.id == seriesId) s.copy(likesCount = (s.likesCount - delta).coerceAtLeast(0L)) else s
                                },
                                statusSnackbar = err.localizedMessage ?: "No se pudo sincronizar el Me gusta."
                            )
                        }
                        _playerState.update { pState ->
                            val currentSeries = pState.series
                            if (currentSeries != null && currentSeries.id == seriesId) {
                                pState.copy(series = currentSeries.copy(likesCount = (currentSeries.likesCount - delta).coerceAtLeast(0L)))
                            } else {
                                pState
                            }
                        }
                    }
            }
        }
    }

    fun toggleMicroDramaLike(microdramaId: String) {
        if (_uiState.value.isAccountBlocked) {
            _uiState.update { it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.") }
            return
        }
        val uid = _uiState.value.currentUserId
        if (uid == null) {
            _uiState.update {
                it.copy(statusSnackbar = "Inicia sesión con Google para dar Me gusta en Firestore.")
            }
            return
        }
        val wasLiked = microdramaId in _uiState.value.likedMicroDramaIds
        val nextLiked = !wasLiked
        val delta = if (nextLiked) 1L else -1L
        _uiState.update { state ->
            state.copy(
                likedMicroDramaIds = if (wasLiked) state.likedMicroDramaIds - microdramaId else state.likedMicroDramaIds + microdramaId,
                microDramas = state.microDramas.map { drama ->
                    if (drama.id == microdramaId) {
                        drama.copy(likesCount = (drama.likesCount + delta).coerceAtLeast(0L))
                    } else {
                        drama
                    }
                }
            )
        }
        _playerState.update { pState ->
            if (pState.standaloneMicroDramaId == microdramaId) {
                val updatedCount = ((pState.series?.likesCount ?: 0L) + delta).coerceAtLeast(0L)
                pState.copy(
                    series = pState.series?.copy(likesCount = updatedCount),
                    episode = pState.episode?.copy(likesCount = updatedCount)
                )
            } else {
                pState
            }
        }
        if (microDramaRepository != null) {
            viewModelScope.launch {
                microDramaRepository.toggleMicroDramaLike(microdramaId, liked = nextLiked)
                    .onSuccess { confirmedCount ->
                        _uiState.update { state ->
                            state.copy(
                                microDramas = state.microDramas.map { drama ->
                                    if (drama.id == microdramaId) drama.copy(likesCount = confirmedCount) else drama
                                }
                            )
                        }
                        _playerState.update { pState ->
                            if (pState.standaloneMicroDramaId == microdramaId) {
                                pState.copy(
                                    series = pState.series?.copy(likesCount = confirmedCount),
                                    episode = pState.episode?.copy(likesCount = confirmedCount)
                                )
                            } else {
                                pState
                            }
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { state ->
                            state.copy(
                                likedMicroDramaIds = if (wasLiked) state.likedMicroDramaIds + microdramaId else state.likedMicroDramaIds - microdramaId,
                                microDramas = state.microDramas.map { drama ->
                                    if (drama.id == microdramaId) {
                                        drama.copy(likesCount = (drama.likesCount - delta).coerceAtLeast(0L))
                                    } else {
                                        drama
                                    }
                                },
                                statusSnackbar = err.localizedMessage ?: "No se pudo registrar tu Me gusta."
                            )
                        }
                        _playerState.update { pState ->
                            if (pState.standaloneMicroDramaId == microdramaId) {
                                val revertedCount = ((pState.series?.likesCount ?: 0L) - delta).coerceAtLeast(0L)
                                pState.copy(
                                    series = pState.series?.copy(likesCount = revertedCount),
                                    episode = pState.episode?.copy(likesCount = revertedCount)
                                )
                            } else {
                                pState
                            }
                        }
                    }
            }
        }
    }

    fun toggleMicroDramaFavorite(microdramaId: String, isFavorite: Boolean? = null) {
        if (_uiState.value.isAccountBlocked) {
            _uiState.update { it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.") }
            return
        }
        val current = _uiState.value.microDramas.firstOrNull { it.id == microdramaId }
        val targetFavorite = isFavorite ?: !(current?.favorite ?: false)
        _uiState.update { state ->
            state.copy(
                microDramas = state.microDramas.map { drama ->
                    if (drama.id == microdramaId) drama.copy(favorite = targetFavorite) else drama
                }
            )
        }
        if (_uiState.value.currentUserId != null && microDramaRepository != null) {
            viewModelScope.launch {
                microDramaRepository.updateFavoriteStatus(microdramaId, targetFavorite)
                    .onFailure { err ->
                        _uiState.update { state ->
                            state.copy(
                                microDramas = state.microDramas.map { drama ->
                                    if (drama.id == microdramaId) drama.copy(favorite = !targetFavorite) else drama
                                },
                                statusSnackbar = err.localizedMessage ?: "No se pudo actualizar el favorito."
                            )
                        }
                    }
            }
        }
    }

    fun toggleMicroDramaBookmark(microdramaId: String, inMyList: Boolean? = null) {
        if (_uiState.value.isAccountBlocked) {
            _uiState.update { it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.") }
            return
        }
        val uid = _uiState.value.currentUserId
        if (uid == null) {
            _uiState.update {
                it.copy(statusSnackbar = "Inicia sesión con Google para guardar microdramas en Mi lista.")
            }
            return
        }
        val cleanId = microdramaId.trim()
        if (cleanId.isBlank()) return
        registerCountableAction("bookmark_microdrama_$cleanId")
        val currentState = _uiState.value
        val currentDrama = currentState.microDramas.firstOrNull { it.id == cleanId }
        val wasInList = cleanId in currentState.myListMicroDramaIds || (currentDrama?.inMyList == true)
        val targetInList = inMyList ?: !wasInList

        _uiState.update { state ->
            state.copy(
                myListMicroDramaIds = if (targetInList) {
                    state.myListMicroDramaIds + cleanId
                } else {
                    state.myListMicroDramaIds - cleanId
                },
                microDramas = state.microDramas.map { drama ->
                    if (drama.id == cleanId) drama.copy(inMyList = targetInList) else drama
                },
                statusSnackbar = if (targetInList) "Añadido a Mi lista" else "Eliminado de Mi lista"
            )
        }
        if (microDramaRepository != null) {
            viewModelScope.launch {
                microDramaRepository.setMicroDramaInMyList(cleanId, targetInList)
                    .onFailure { err ->
                        _uiState.update { state ->
                            state.copy(
                                myListMicroDramaIds = if (wasInList) {
                                    state.myListMicroDramaIds + cleanId
                                } else {
                                    state.myListMicroDramaIds - cleanId
                                },
                                microDramas = state.microDramas.map { drama ->
                                    if (drama.id == cleanId) drama.copy(inMyList = wasInList) else drama
                                },
                                statusSnackbar = err.localizedMessage ?: "No se pudo actualizar Mi lista."
                            )
                        }
                    }
            }
        }
    }

    fun shareSeries(context: Context, series: Series) {
        registerCountableAction("share_${series.id}")
        val url = ChispaDeepLinkParser.buildSeriesShareUrl(series.id)
        val shareText = context.getString(R.string.share_series_text, series.title, series.category, url)
        launchShareChooser(context, series.title, shareText)
    }

    fun shareEpisode(context: Context, series: Series, episodeNumber: Long) {
        registerCountableAction("share_${series.id}_ep_$episodeNumber")
        val url = ChispaDeepLinkParser.buildEpisodeShareUrl(series.id, episodeNumber)
        val shareText = context.getString(R.string.share_episode_text, episodeNumber.toInt(), series.title, url)
        launchShareChooser(context, "${series.title} · Ep. $episodeNumber", shareText)
    }

    fun shareMicroDrama(context: Context, microDramaId: String, title: String) {
        registerCountableAction("share_md_$microDramaId")
        val url = ChispaDeepLinkParser.buildMicroDramaShareUrl(microDramaId)
        val shareText = context.getString(R.string.share_microdrama_text, title, url)
        launchShareChooser(context, title, shareText)
    }

    fun submitContentReport(
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        details: String
    ) {
        val state = _uiState.value
        if (state.isAccountBlocked) {
            _uiState.update { it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.") }
            return
        }
        val uid = state.currentUserId
        if (uid == null) {
            _uiState.update { it.copy(statusSnackbar = "Inicia sesión con Google para enviar una denuncia.") }
            return
        }
        viewModelScope.launch {
            repository.submitContentReport(uid, targetType, targetId, targetTitle, reason, details)
                .onSuccess {
                    _uiState.update { it.copy(statusSnackbar = "Denuncia enviada a moderación. Gracias por tu aviso.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = err.localizedMessage ?: "No se pudo enviar la denuncia.") }
                }
        }
    }

    private fun launchShareChooser(context: Context, subject: String, shareText: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, context.getString(R.string.share_chooser_title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        ChispaNotifications.ensureChannels(context)
        val snap = localStore.saveNotificationsEnabled(enabled)
        _uiState.update { state ->
            state.copy(
                localSnapshot = snap,
                userProfile = state.userProfile?.copy(notificationsOptIn = enabled),
                statusSnackbar = context.getString(
                    if (enabled) R.string.myspace_notifications_active
                    else R.string.myspace_notifications_inactive
                )
            )
        }
        val uid = _uiState.value.currentUserId
        viewModelScope.launch {
            if (uid != null) {
                repository.updateNotificationOptIn(uid, enabled)
            }
            ChispaNotifications.syncFcmTopicAndToken(
                enabled = enabled,
                userId = uid,
                repository = repository
            )
        }
    }

    fun showStatusMessage(message: String) {
        _uiState.update { it.copy(statusSnackbar = message) }
    }

    fun updateSearchQuery(query: String) {
        // NOTE: Do NOT call registerCountableAction here — typing in search must never count as an ad action!
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "") }
    }

    fun saveConsent(gdprConsent: Boolean, analyticsOptIn: Boolean) {
        val snap = localStore.saveConsent(gdprConsent, analyticsOptIn)
        adEngine.setPersonalizedAdsAllowed(gdprConsent && analyticsOptIn)
        _uiState.update {
            it.copy(
                localSnapshot = snap,
                adTestMetrics = adEngine.getMetrics(it.monetizationConfig),
                statusSnackbar = "Preferencias de privacidad guardadas"
            )
        }
        val uid = _uiState.value.currentUserId
        if (uid != null) {
            viewModelScope.launch {
                repository.updateConsentPreferences(uid, gdprConsent, analyticsOptIn)
            }
        }
    }

    fun initializeMonetizationSdks(context: Context) {
        val cfg = _uiState.value.monetizationConfig
        val activity = context.findActivity()
        if (activity != null && !cfg.adsTestMode) {
            ChispaAdMobController.requestUmpConsentIfRequired(activity) { canRequest ->
                if (canRequest) {
                    adEngine.setPersonalizedAdsAllowed(true)
                    refreshAdMetrics()
                    ChispaAdMobController.preloadInterstitial(
                        activity,
                        AdPlacement.resolveInterstitialUnitId(AdPlacement.INTERSTITIAL_NAV.placementId, cfg)
                    )
                    ChispaAdMobController.preloadRewarded(
                        activity,
                        AdPlacement.resolveRewardedUnitId(cfg)
                    )
                }
            }
        }
        getOrCreateBillingManager(context).queryCatalogPrices { offers ->
            if (offers.isNotEmpty()) {
                _uiState.update { it.copy(playProductOffers = offers) }
            }
        }
    }

    fun unlockEpisodeWithTestAd(episodeId: String) {
        val state = _uiState.value
        if (state.isDailyRewardedCapReached) {
            _uiState.update {
                it.copy(
                    statusSnackbar = "Has alcanzado el límite diario de ${state.monetizationConfig.dailyRewardedAdLimit} anuncios. Usa Chispas o CHISPA VIP."
                )
            }
            return
        }
        adEngine.recordRewardedPreviewUnlocked(episodeId)
        val snap = localStore.unlockEpisodeWithTestAd(episodeId)
        _uiState.update {
            it.copy(
                localSnapshot = snap,
                adTestMetrics = adEngine.getMetrics(it.monetizationConfig),
                statusSnackbar = "Episodio desbloqueado (${(it.monetizationConfig.dailyRewardedAdLimit - it.rewardedAdsWatchedToday).coerceAtLeast(0)} anuncios hoy)"
            )
        }
        val uid = state.currentUserId
        val verifyUrl = state.monetizationConfig.backendVerifyUrl
        if (uid != null && ChispaPaymentVerifier.deriveEndpointUrl(verifyUrl, "syncRewardedAdUnlock") != null) {
            viewModelScope.launch {
                ChispaPaymentVerifier.syncCloudRewardedAdUnlock(verifyUrl, Firebase.auth.currentUser, episodeId)
                    .onFailure { err ->
                        ChispaTelemetry.recordNonFatal("rewarded_ad_sync", "Rewarded ad unlock cloud sync failed", err)
                    }
            }
        }
    }

    fun unlockEpisodeWithRewardedAd(context: Context, episodeId: String, onUnlocked: () -> Unit = {}) {
        val state = _uiState.value
        val cfg = state.monetizationConfig
        if (state.isDailyRewardedCapReached) {
            _uiState.update {
                it.copy(
                    statusSnackbar = "Límite diario de ${cfg.dailyRewardedAdLimit} desbloqueos por anuncio alcanzado. Usa Chispas o VIP."
                )
            }
            return
        }
        if (cfg.adsTestMode) {
            unlockEpisodeWithTestAd(episodeId)
            onUnlocked()
            return
        }
        val activity = context.findActivity()
        val rewardedUnitId = AdPlacement.resolveRewardedUnitId(cfg)
        ChispaAdMobController.showRewardedAd(
            activity = activity,
            adUnitId = rewardedUnitId,
            onRewardEarned = {
                unlockEpisodeWithTestAd(episodeId)
                onUnlocked()
            },
            onDismissedWithoutReward = {
                _uiState.update {
                    it.copy(statusSnackbar = "Completa el anuncio bonificado para desbloquear el episodio.")
                }
            },
            onUnavailable = {
                _uiState.update {
                    it.copy(statusSnackbar = "Anuncio bonificado cargando. Inténtalo en unos segundos o usa CHISPA VIP.")
                }
            }
        )
    }

    fun claimDailyCheckIn() {
        val state = _uiState.value
        if (!state.canClaimDailyCheckIn) {
            _uiState.update { it.copy(statusSnackbar = "Ya recogiste tus Chispas diarias hoy. Vuelve mañana.") }
            return
        }
        val uid = state.currentUserId
        val verifyUrl = state.monetizationConfig.backendVerifyUrl
        if (uid != null && ChispaPaymentVerifier.deriveEndpointUrl(verifyUrl, "claimDailyCheckIn") != null) {
            viewModelScope.launch {
                ChispaPaymentVerifier.claimCloudDailyCheckIn(verifyUrl, Firebase.auth.currentUser)
                    .onSuccess { (granted, streak) ->
                        val (snap, _) = localStore.claimDailyCheckIn()
                        _uiState.update {
                            it.copy(
                                localSnapshot = snap,
                                statusSnackbar = if (granted > 0L) "+$granted Chispas recibidas · Racha día $streak" else "Check-in diario ya reclamado hoy"
                            )
                        }
                    }
                    .onFailure {
                        val (snap, granted) = localStore.claimDailyCheckIn()
                        _uiState.update {
                            it.copy(
                                localSnapshot = snap,
                                statusSnackbar = if (granted > 0L) "+$granted Chispas diarias añadidas (racha ${snap.checkInStreak})" else "Check-in ya completado hoy"
                            )
                        }
                    }
            }
        } else {
            val (snap, granted) = localStore.claimDailyCheckIn()
            _uiState.update {
                it.copy(
                    localSnapshot = snap,
                    statusSnackbar = if (granted > 0L) "+$granted Chispas recibidas · Racha día ${snap.checkInStreak}" else "Ya recogiste tus Chispas hoy."
                )
            }
        }
    }

    fun unlockEpisodeWithCoins(episode: Episode, onUnlocked: () -> Unit = {}) {
        val state = _uiState.value
        val cost = state.effectiveCoinCost(episode)
        if (state.isEpisodeUnlocked(episode)) {
            onUnlocked()
            return
        }
        if (state.effectiveCoinBalance < cost) {
            _uiState.update {
                it.copy(statusSnackbar = "Te faltan ${cost - state.effectiveCoinBalance} Chispas. Recoge tu check-in o recarga monedas.")
            }
            return
        }
        val uid = state.currentUserId
        val verifyUrl = state.monetizationConfig.backendVerifyUrl
        if (uid != null && state.userWallet != null && ChispaPaymentVerifier.deriveEndpointUrl(verifyUrl, "unlockEpisodeWithCoins") != null) {
            viewModelScope.launch {
                ChispaPaymentVerifier.spendCloudCoinsForEpisode(verifyUrl, Firebase.auth.currentUser, episode.id, cost)
                    .onSuccess {
                        val (snap, _) = localStore.spendCoinsToUnlockEpisode(episode.id, cost)
                        _uiState.update {
                            it.copy(
                                localSnapshot = snap,
                                statusSnackbar = "Episodio ${episode.episodeNumber} desbloqueado por $cost Chispas"
                            )
                        }
                        onUnlocked()
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(statusSnackbar = err.localizedMessage ?: "No se pudo canjear Chispas")
                        }
                    }
            }
        } else {
            val (snap, ok) = localStore.spendCoinsToUnlockEpisode(episode.id, cost)
            if (ok) {
                _uiState.update {
                    it.copy(
                        localSnapshot = snap,
                        statusSnackbar = "Episodio ${episode.episodeNumber} desbloqueado por $cost Chispas"
                    )
                }
                onUnlocked()
            } else {
                _uiState.update {
                    it.copy(statusSnackbar = "Saldo insuficiente: necesitas $cost Chispas.")
                }
            }
        }
    }

    private fun handlePlayBillingEvent(context: Context, event: PlayBillingEvent) {
        when (event) {
            is PlayBillingEvent.PurchaseSubmittedForVerification -> {
                val uid = _uiState.value.currentUserId ?: return
                val receipt = event.receipt
                val cfg = _uiState.value.monetizationConfig
                viewModelScope.launch {
                    repository.createPendingPaymentIntent(
                        userId = uid,
                        amountCents = receipt.amountCents,
                        itemType = receipt.itemType,
                        itemId = receipt.itemId,
                        providerReferenceOverride = "play_billing_${receipt.purchaseToken}"
                    ).onSuccess { (paymentId, _) ->
                        when (
                            val verifyRes = ChispaPaymentVerifier.verifyPlayPurchaseWithBackend(
                                backendVerifyUrl = cfg.backendVerifyUrl,
                                user = Firebase.auth.currentUser,
                                packageName = context.packageName,
                                receipt = receipt,
                                paymentId = paymentId
                            )
                        ) {
                            is BackendVerifyResult.Verified -> {
                                if (receipt.itemType == "episode" || receipt.itemType == "coins") {
                                    billingManager?.consumeInAppPurchase(receipt.purchaseToken)
                                }
                                if (receipt.itemType == "coins") {
                                    val coins = ChispaCoinEconomy.coinsForPackItem(receipt.itemId)
                                    val snap = localStore.creditCoins(coins)
                                    _uiState.update { it.copy(localSnapshot = snap) }
                                } else if (receipt.itemType == "episode") {
                                    val resolvedEpisodeId = receipt.itemId
                                        .takeIf { it.isNotBlank() && it != com.example.data.ChispaPlayProducts.SINGLE_EPISODE_ID }
                                        ?: _uiState.value.localSnapshot.pendingEpisodePurchaseId
                                        ?: receipt.itemId
                                    val snap = localStore.markEpisodePurchased(resolvedEpisodeId)
                                    _uiState.update { it.copy(localSnapshot = snap) }
                                }
                                _uiState.update {
                                    it.copy(
                                        statusSnackbar = when (receipt.itemType) {
                                            "episode" -> "¡Episodio desbloqueado! Compra verificada."
                                            "coins" -> "¡Chispas añadidas a tu cartera! Compra verificada."
                                            else -> "¡Compra verificada! Tu acceso CHISPA VIP ya está activo."
                                        }
                                    )
                                }
                            }
                            is BackendVerifyResult.Pending -> {
                                _uiState.update {
                                    it.copy(statusSnackbar = "Compra recibida (${verifyRes.reason}). Sincronizando activación...")
                                }
                            }
                            is BackendVerifyResult.Unconfigured -> {
                                _uiState.update {
                                    it.copy(statusSnackbar = "Compra registrada en Google Play. Pendiente de verificación en servidor.")
                                }
                            }
                            is BackendVerifyResult.Error -> {
                                ChispaTelemetry.recordNonFatal("play_billing", verifyRes.message)
                                _uiState.update {
                                    it.copy(statusSnackbar = "Token enviado; verificación diferida (${verifyRes.message}).")
                                }
                            }
                        }
                    }.onFailure { err ->
                        ChispaTelemetry.recordNonFatal("play_billing_intent", "Failed creating payment intent", err)
                        _uiState.update {
                            it.copy(statusSnackbar = "Error al registrar token Play: ${err.localizedMessage}")
                        }
                    }
                }
            }
            is PlayBillingEvent.PendingSettlement -> {
                _uiState.update {
                    it.copy(statusSnackbar = "Pago pendiente en Google Play (${event.productId}).")
                }
            }
            is PlayBillingEvent.Cancelled -> {
                val snap = localStore.setPendingEpisodePurchase(null)
                _uiState.update {
                    it.copy(localSnapshot = snap, statusSnackbar = "Compra cancelada.")
                }
            }
            is PlayBillingEvent.PlayStoreUnavailableOrUnconfigured -> {
                _uiState.update { it.copy(statusSnackbar = event.reason) }
            }
            is PlayBillingEvent.Error -> {
                ChispaTelemetry.recordNonFatal("play_billing_client", event.message)
                _uiState.update { it.copy(statusSnackbar = event.message) }
            }
        }
    }

    private fun getOrCreateBillingManager(context: Context): ChispaBillingManager {
        return billingManager ?: ChispaBillingManager(context) { event ->
            handlePlayBillingEvent(context, event)
        }.also { billingManager = it }
    }

    fun purchaseWithGooglePlay(context: Context, itemType: String, itemId: String, amountCents: Long) {
        val uid = _uiState.value.currentUserId
        if (uid == null) {
            _uiState.update {
                it.copy(statusSnackbar = "Inicia sesión con Google para vincular tu suscripción y verificar el pago.")
            }
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            _uiState.update {
                it.copy(statusSnackbar = "Se requiere pantalla activa para iniciar Google Play Billing.")
            }
            return
        }
        val effectiveItemId = if (itemType == "episode") {
            val snap = localStore.setPendingEpisodePurchase(itemId)
            _uiState.update { it.copy(localSnapshot = snap) }
            itemId
        } else {
            itemId
        }
        getOrCreateBillingManager(context).launchPurchase(activity, uid, itemType, effectiveItemId, amountCents)
    }

    fun restorePlayPurchases(context: Context) {
        if (_uiState.value.currentUserId == null) {
            _uiState.update { it.copy(statusSnackbar = "Inicia sesión para restaurar compras de Google Play.") }
            return
        }
        getOrCreateBillingManager(context).restorePurchases()
    }

    fun openExternalStripeCheckout(context: Context) {
        val uid = _uiState.value.currentUserId
        val url = _uiState.value.monetizationConfig.stripeCheckoutUrl
        if (!ChispaPaymentVerifier.openStripeCheckoutUrl(context, url, uid)) {
            _uiState.update {
                it.copy(statusSnackbar = "Pasarela web Stripe no configurada aún en el Panel Admin.")
            }
        }
    }

    fun requestPaymentVerification(itemType: String, itemId: String, amountCents: Long) {
        val uid = _uiState.value.currentUserId
        if (uid == null) {
            _uiState.update {
                it.copy(statusSnackbar = "Inicia sesión con Google para vincular tu suscripción y verificar el pago.")
            }
            return
        }
        viewModelScope.launch {
            repository.createPendingPaymentIntent(uid, amountCents, itemType, itemId)
                .onSuccess { (_, ref) ->
                    _uiState.update {
                        it.copy(
                            statusSnackbar = "Solicitud registrada ($ref). Pendiente de verificación en servidor."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al crear intención de pago: ${err.localizedMessage}") }
                }
        }
    }

    // --- PLAYER LIFECYCLE ---

    fun openEpisode(
        seriesId: String,
        episodeNumber: Long,
        startSecondOverride: Int? = null
    ): Boolean {
        val state = _uiState.value
        if (state.isAccountBlocked) {
            _uiState.update {
                it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.")
            }
            return false
        }
        val series = state.series.firstOrNull { it.id == seriesId } ?: return false
        if (!series.isPlayable) {
            _uiState.update {
                it.copy(statusSnackbar = "Esta serie aún no tiene episodios publicados.")
            }
            return false
        }
        val seriesEpisodes = state.episodes
            .filter { it.seriesId == seriesId && it.visibility == "public" }
            .sortedBy { it.episodeNumber }

        val episode = seriesEpisodes.firstOrNull { it.episodeNumber == episodeNumber } ?: return false
        if (!com.example.model.ChispaCdnValidator.isReleaseWindowOpen(episode.scheduledAt)) {
            _uiState.update {
                it.copy(statusSnackbar = "Estreno programado para ${episode.scheduledAt}. Disponible pronto.")
            }
            return false
        }
        if (!episode.hasPlayableContent) {
            _uiState.update {
                it.copy(statusSnackbar = "Este episodio aún no tiene contenido de vídeo ni escenas disponibles.")
            }
            return false
        }
        if (!state.isEpisodeUnlocked(episode)) {
            _uiState.update {
                it.copy(statusSnackbar = "Episodio ${episode.episodeNumber} es Premium. Desbloquéalo para verlo.")
            }
            return false
        }

        countdownJob?.cancel()
        adEngine.setPlaybackOrCountdownActive(true)
        _uiState.update {
            it.copy(
                activeAd = null,
                adTestMetrics = adEngine.getMetrics(it.monetizationConfig)
            )
        }

        val savedSeconds = state.progressByEpisode[episode.id]?.let { prog ->
            if (prog.completed || prog.progressSeconds >= episode.durationSeconds) 0 else prog.progressSeconds.toInt()
        } ?: 0
        val effectiveStartSecond = startSecondOverride
            ?.coerceIn(0, (episode.durationSeconds.toInt() - 1).coerceAtLeast(0))
            ?: savedSeconds

        _playerState.value = PlayerPlaybackUiState(
            series = series,
            episode = episode,
            allSeriesEpisodes = seriesEpisodes,
            isPlaying = true,
            currentPositionSeconds = effectiveStartSecond,
            durationSeconds = episode.durationSeconds.toInt().coerceAtLeast(1),
            playbackSpeed = _playerState.value.playbackSpeed,
            volume = _playerState.value.volume,
            isMuted = _playerState.value.isMuted,
            isFullscreen = _playerState.value.isFullscreen,
            showSubtitles = _playerState.value.showSubtitles,
            videoQuality = _playerState.value.videoQuality,
            preferredLanguage = _playerState.value.preferredLanguage,
            isPreviewMode = false,
            showEndCard = false,
            isSeriesFinale = false,
            countdownSeconds = 3,
            autoplayCancelled = false,
            nextEpisode = seriesEpisodes.firstOrNull { it.episodeNumber == episode.episodeNumber + 1L },
            playerError = null
        )

        recordHistoryAndStartEvent(series, episode)
        return true
    }

    fun recordLandingProgress(seriesId: String, episode: Episode, progressSeconds: Int) {
        val duration = episode.durationSeconds.toInt().coerceAtLeast(1)
        val clamped = progressSeconds.coerceIn(0, duration)
        if (clamped <= 0) return
        persistProgress(
            seriesId = seriesId,
            episode = episode,
            progressSeconds = clamped.toLong(),
            completed = clamped >= duration
        )
    }

    fun previewStudioEpisode(project: StudioProject, episodeDraft: StudioEpisodeDraft): Boolean {
        if (!_uiState.value.isAdmin) return false
        val scenes = StudioSerialization.decodeScenes(episodeDraft.scenesJson)
        val cuesJson = if (episodeDraft.subtitlesJson.isNotBlank() && episodeDraft.subtitlesJson != "[]") {
            episodeDraft.subtitlesJson
        } else {
            StudioSerialization.encodeSubtitlesJson(StudioSerialization.buildSubtitleCuesFromScenes(scenes))
        }
        val previewSeries = Series(
            id = project.linkedSeriesId.ifBlank { project.projectId },
            title = project.title.ifBlank { project.provisionalTitle },
            description = project.synopsis.ifBlank { project.concept },
            category = project.genre,
            status = "published",
            visibility = "public",
            episodeCount = project.plannedEpisodes
        )
        val previewEpisode = Episode(
            id = episodeDraft.id,
            seriesId = previewSeries.id,
            episodeNumber = episodeDraft.episodeNumber,
            title = episodeDraft.title,
            description = episodeDraft.synopsis.ifBlank { episodeDraft.openingHook },
            videoUrl = episodeDraft.videoUrl.trim(),
            durationSeconds = episodeDraft.durationSeconds.coerceAtLeast(15L),
            premium = false,
            coinCost = 0L,
            status = "published",
            visibility = "public",
            subtitlesJson = cuesJson
        )
        countdownJob?.cancel()
        adEngine.setPlaybackOrCountdownActive(true)
        _playerState.value = PlayerPlaybackUiState(
            series = previewSeries,
            episode = previewEpisode,
            allSeriesEpisodes = listOf(previewEpisode),
            isPlaying = true,
            currentPositionSeconds = 0,
            durationSeconds = previewEpisode.durationSeconds.toInt().coerceAtLeast(1),
            playbackSpeed = _playerState.value.playbackSpeed,
            volume = _playerState.value.volume,
            isMuted = _playerState.value.isMuted,
            isFullscreen = _playerState.value.isFullscreen,
            showSubtitles = true,
            videoQuality = _playerState.value.videoQuality,
            preferredLanguage = _playerState.value.preferredLanguage,
            isPreviewMode = true
        )
        return true
    }

    fun openStandaloneMicroDrama(drama: MicroDrama): Boolean {
        val state = _uiState.value
        if (state.isAccountBlocked) {
            _uiState.update {
                it.copy(statusSnackbar = "Tu cuenta ha sido suspendida por administración.")
            }
            return false
        }
        val targetSeriesId = drama.seriesId?.takeIf { it.isNotBlank() } ?: drama.id
        val targetEpisodeNumber = (drama.episodeNumber ?: 1L).coerceAtLeast(1L)
        val safeDuration = drama.effectiveDurationSeconds.coerceAtLeast(1L)
        val standaloneSeries = Series(
            id = targetSeriesId,
            title = drama.title,
            description = drama.description,
            category = drama.effectiveCategory,
            posterUrl = drama.effectiveThumbnailUrl,
            castSummary = drama.metadata.cast.joinToString(", "),
            tags = drama.metadata.tags,
            status = "published",
            visibility = "public",
            episodeCount = 1L,
            likesCount = drama.likesCount.coerceAtLeast(0L)
        )
        val standaloneEpisode = Episode(
            id = drama.id,
            seriesId = targetSeriesId,
            episodeNumber = targetEpisodeNumber,
            title = drama.title,
            description = drama.description,
            videoUrl = drama.videoUrl,
            durationSeconds = safeDuration,
            premium = false,
            coinCost = 0L,
            status = "published",
            visibility = "public",
            likesCount = drama.likesCount.coerceAtLeast(0L)
        )
        countdownJob?.cancel()
        adEngine.setPlaybackOrCountdownActive(true)
        _playerState.value = PlayerPlaybackUiState(
            series = standaloneSeries,
            episode = standaloneEpisode,
            allSeriesEpisodes = listOf(standaloneEpisode),
            isPlaying = true,
            currentPositionSeconds = 0,
            durationSeconds = safeDuration.toInt().coerceAtLeast(1),
            playbackSpeed = _playerState.value.playbackSpeed,
            volume = _playerState.value.volume,
            isMuted = _playerState.value.isMuted,
            isFullscreen = _playerState.value.isFullscreen,
            showSubtitles = _playerState.value.showSubtitles,
            videoQuality = _playerState.value.videoQuality,
            preferredLanguage = _playerState.value.preferredLanguage,
            isPreviewMode = false,
            standaloneMicroDramaId = drama.id
        )
        recordHistoryAndStartEvent(standaloneSeries, standaloneEpisode)
        return true
    }

    private fun recordHistoryAndStartEvent(series: Series, episode: Episode) {
        val snap = localStore.recordHistory(
            seriesId = series.id,
            episodeId = episode.id,
            episodeNumber = episode.episodeNumber,
            seriesTitle = series.title,
            episodeTitle = episode.title
        )
        applyLocalSnapshot(snap)

        val uid = _uiState.value.currentUserId
        if (uid != null) {
            viewModelScope.launch {
                repository.recordWatchHistory(
                    userId = uid,
                    seriesId = series.id,
                    episodeId = episode.id,
                    episodeNumber = episode.episodeNumber,
                    seriesTitle = series.title,
                    episodeTitle = episode.title
                )
                if (_uiState.value.localSnapshot.analyticsOptIn || _uiState.value.userProfile?.analyticsOptIn == true) {
                    repository.logAnalyticsEvent(uid, "episode_start", series.id, episode.id, 0L)
                }
            }
        }
    }

    fun togglePlayPause() {
        _playerState.update { state ->
            if (state.showEndCard) state else state.copy(isPlaying = !state.isPlaying)
        }
    }

    fun setPlaying(playing: Boolean) {
        _playerState.update { it.copy(isPlaying = playing) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 2.0f)
        _playerState.update { it.copy(playbackSpeed = clamped) }
    }

    fun cyclePlaybackSpeed() {
        val options = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
        val current = _playerState.value.playbackSpeed
        val idx = options.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = options[(idx + 1) % options.size]
        setPlaybackSpeed(next)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _playerState.update { state ->
            state.copy(
                volume = clamped,
                isMuted = clamped <= 0.001f
            )
        }
    }

    fun toggleMute() {
        _playerState.update { state ->
            val nextMuted = !state.isMuted
            state.copy(
                isMuted = nextMuted,
                volume = if (!nextMuted && state.volume <= 0.01f) 0.8f else state.volume
            )
        }
    }

    fun toggleFullscreen() {
        _playerState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun toggleSubtitles() {
        _playerState.update { it.copy(showSubtitles = !it.showSubtitles) }
    }

    fun setVideoQuality(quality: String) {
        val allowed = if (quality in listOf("Auto", "1080p", "720p", "480p")) quality else "Auto"
        _playerState.update { it.copy(videoQuality = allowed) }
    }

    fun setPreferredLanguage(language: String) {
        val allowed = if (language in listOf("Auto", "Español", "English", "Português")) language else "Auto"
        _playerState.update { it.copy(preferredLanguage = allowed) }
    }

    fun seekToSecond(second: Int) {
        val current = _playerState.value
        val ep = current.episode ?: return
        val series = current.series ?: return
        val clamped = second.coerceIn(0, current.durationSeconds)
        _playerState.update { it.copy(currentPositionSeconds = clamped) }
        persistProgress(series.id, ep, clamped.toLong(), completed = clamped >= current.durationSeconds)
    }

    fun onPlaybackTick(second: Int) {
        val current = _playerState.value
        val ep = current.episode ?: return
        val series = current.series ?: return
        if (current.showEndCard) return

        val clamped = second.coerceIn(0, current.durationSeconds)
        _playerState.update { it.copy(currentPositionSeconds = clamped) }

        if (clamped > 0 && clamped % 5 == 0) {
            persistProgress(series.id, ep, clamped.toLong(), completed = false)
        }
        if (clamped >= current.durationSeconds) {
            onEpisodeCompleted()
        }
    }

    fun onEpisodeCompleted() {
        val current = _playerState.value
        val series = current.series ?: return
        val ep = current.episode ?: return
        if (current.showEndCard) return

        persistProgress(series.id, ep, current.durationSeconds.toLong(), completed = true)
        adEngine.setPlaybackOrCountdownActive(true) // Keep ad lock during 3s countdown!

        val uid = _uiState.value.currentUserId
        if (uid != null && (_uiState.value.localSnapshot.analyticsOptIn || _uiState.value.userProfile?.analyticsOptIn == true)) {
            viewModelScope.launch {
                repository.logAnalyticsEvent(uid, "episode_complete", series.id, ep.id, current.durationSeconds.toLong())
            }
        }

        val nextEp = current.allSeriesEpisodes.firstOrNull { it.episodeNumber == ep.episodeNumber + 1L }
        val isFinale = nextEp == null

        _playerState.update {
            it.copy(
                isPlaying = false,
                currentPositionSeconds = it.durationSeconds,
                showEndCard = true,
                isSeriesFinale = isFinale,
                nextEpisode = nextEp,
                countdownSeconds = 3,
                autoplayCancelled = false
            )
        }

        if (nextEp != null) {
            startAutoplayCountdown(series.id, nextEp)
        }
    }

    private fun startAutoplayCountdown(seriesId: String, nextEpisode: Episode) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                if (_playerState.value.autoplayCancelled) return@launch
                _playerState.update { it.copy(countdownSeconds = sec) }
                delay(1000L)
            }
            if (!_playerState.value.autoplayCancelled && _playerState.value.showEndCard) {
                if (_uiState.value.isEpisodeUnlocked(nextEpisode)) {
                    openEpisode(seriesId, nextEpisode.episodeNumber)
                } else {
                    _playerState.update { it.copy(countdownSeconds = 0, autoplayCancelled = true) }
                    _uiState.update {
                        it.copy(statusSnackbar = "El episodio ${nextEpisode.episodeNumber} requiere acceso Premium.")
                    }
                }
            }
        }
    }

    fun cancelAutoplay() {
        countdownJob?.cancel()
        _playerState.update { it.copy(autoplayCancelled = true) }
    }

    fun continueNextEpisodeNow() {
        val state = _playerState.value
        val series = state.series ?: return
        val nextEp = state.nextEpisode ?: return
        countdownJob?.cancel()
        openEpisode(series.id, nextEp.episodeNumber)
    }

    fun closePlayer() {
        countdownJob?.cancel()
        val state = _playerState.value
        val series = state.series
        val ep = state.episode
        if (series != null && ep != null && !state.showEndCard && state.currentPositionSeconds > 0) {
            persistProgress(series.id, ep, state.currentPositionSeconds.toLong(), completed = false)
            val uid = _uiState.value.currentUserId
            if (uid != null && (_uiState.value.localSnapshot.analyticsOptIn || _uiState.value.userProfile?.analyticsOptIn == true)) {
                viewModelScope.launch {
                    repository.logAnalyticsEvent(uid, "episode_abandon", series.id, ep.id, state.currentPositionSeconds.toLong())
                }
            }
        }
        adEngine.setPlaybackOrCountdownActive(false)
        _playerState.value = PlayerPlaybackUiState()
        refreshAdMetrics()
    }

    fun setPlayerError(message: String?) {
        if (!message.isNullOrBlank()) {
            ChispaTelemetry.recordNonFatal("video_player", message)
        }
        _playerState.update { it.copy(playerError = message, isPlaying = false) }
    }

    private fun persistProgress(
        seriesId: String,
        episode: Episode,
        progressSeconds: Long,
        completed: Boolean
    ) {
        val snap = localStore.saveProgress(
            seriesId = seriesId,
            episodeId = episode.id,
            episodeNumber = episode.episodeNumber,
            progressSeconds = progressSeconds,
            durationSeconds = episode.durationSeconds,
            completed = completed
        )
        applyLocalSnapshot(snap)

        val uid = _uiState.value.currentUserId
        if (uid != null) {
            viewModelScope.launch {
                repository.saveWatchProgress(
                    userId = uid,
                    seriesId = seriesId,
                    episodeId = episode.id,
                    episodeNumber = episode.episodeNumber,
                    progressSeconds = progressSeconds,
                    durationSeconds = episode.durationSeconds,
                    completed = completed
                )
            }
        }
    }

    fun loadMoreCatalogSeries() {
        val state = _uiState.value
        if (state.currentUserId == null || state.isLoadingMoreCatalog) return
        _uiState.update { it.copy(isLoadingMoreCatalog = true) }
        viewModelScope.launch {
            repository.fetchSeriesPage(lastVisible = seriesPageCursor, pageSize = 25L)
                .onSuccess { page ->
                    seriesPageCursor = page.lastSnapshot
                    _uiState.update { current ->
                        val merged = (current.series + page.items).distinctBy { it.id }
                        current.copy(
                            series = merged,
                            hasMoreSeries = page.hasMore,
                            isLoadingMoreCatalog = false
                        )
                    }
                }
                .onFailure { err ->
                    ChispaTelemetry.recordNonFatal("pagination_series", "Failed loading next series page", err)
                    _uiState.update { it.copy(isLoadingMoreCatalog = false) }
                }
        }
    }

    fun loadMoreMicroDramas() {
        val state = _uiState.value
        val repo = microDramaRepository ?: return
        if (state.currentUserId == null || state.isLoadingMoreCatalog) return
        _uiState.update { it.copy(isLoadingMoreCatalog = true) }
        viewModelScope.launch {
            repo.fetchMicroDramasPage(lastVisible = microDramaPageCursor, pageSize = 20L)
                .onSuccess { page ->
                    microDramaPageCursor = page.lastSnapshot
                    _uiState.update { current ->
                        val merged = (current.microDramas + page.items).distinctBy { it.id }
                        current.copy(
                            microDramas = merged,
                            hasMoreMicroDramas = page.hasMore,
                            isLoadingMoreCatalog = false
                        )
                    }
                }
                .onFailure { err ->
                    ChispaTelemetry.recordNonFatal("pagination_microdramas", "Failed loading next microdramas page", err)
                    _uiState.update { it.copy(isLoadingMoreCatalog = false) }
                }
        }
    }

    // --- ADMIN ACTIONS ---

    fun refreshAdminData() {
        if (!_uiState.value.isAdmin) return
        _uiState.update { it.copy(isAdminLoading = true, adminError = null) }
        viewModelScope.launch {
            val backendUrl = _uiState.value.monetizationConfig.backendVerifyUrl
            val usersRes = repository.fetchAdminUsers()
            val paymentsRes = repository.fetchAdminPayments()
            val analyticsRes = repository.fetchRealAnalyticsSummary(backendUrl)
            val logsRes = studioRepository?.fetchAdminActivityLogs()
            val reportsRes = repository.fetchAdminContentReports()
            _uiState.update {
                it.copy(
                    isAdminLoading = false,
                    adminUsers = usersRes.getOrDefault(emptyList()),
                    adminPayments = paymentsRes.getOrDefault(emptyList()),
                    adminAnalytics = analyticsRes.getOrNull(),
                    adminActivityLogs = logsRes?.getOrDefault(emptyList()) ?: it.adminActivityLogs,
                    adminReports = reportsRes.getOrDefault(emptyList()),
                    adminError = analyticsRes.exceptionOrNull()?.localizedMessage
                        ?: paymentsRes.exceptionOrNull()?.localizedMessage
                        ?: usersRes.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun resolveContentReportAdmin(
        report: ContentReport,
        newStatus: String,
        resolutionNote: String,
        hideTarget: Boolean
    ) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.resolveContentReportAsAdmin(report, newStatus, resolutionNote, hideTarget)
                .onSuccess {
                    val effectiveStatus = if (hideTarget) "hidden" else newStatus
                    studioRepository?.logAdminActivity(
                        action = if (hideTarget) "moderate_hide_content" else "moderate_report_$effectiveStatus",
                        targetType = report.targetType,
                        targetId = report.targetId,
                        summary = "Moderación «${report.targetTitle}»: $effectiveStatus"
                    )
                    _uiState.update { state ->
                        val updatedSeries = if (hideTarget && report.targetType == "series") {
                            state.series.map { s -> if (s.id == report.targetId) s.copy(visibility = "hidden") else s }
                        } else state.series
                        val updatedEpisodes = if (hideTarget && report.targetType == "episode") {
                            state.episodes.map { ep -> if (ep.id == report.targetId) ep.copy(visibility = "hidden") else ep }
                        } else state.episodes
                        val updatedMicro = if (hideTarget && report.targetType == "microdrama") {
                            state.microDramas.map { md -> if (md.id == report.targetId) md.copy(visibility = "hidden") else md }
                        } else state.microDramas
                        val updatedReports = state.adminReports.map { r ->
                            if (r.id == report.id) r.copy(status = effectiveStatus, resolutionNote = resolutionNote) else r
                        }
                        state.copy(
                            series = updatedSeries,
                            episodes = updatedEpisodes,
                            microDramas = updatedMicro,
                            adminReports = updatedReports,
                            statusSnackbar = if (hideTarget) {
                                "Contenido ocultado del catálogo público y denuncia cerrada"
                            } else {
                                "Denuncia marcada como $effectiveStatus"
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(statusSnackbar = err.localizedMessage ?: "Error al moderar denuncia")
                    }
                }
        }
    }

    fun toggleUserBlockedAdmin(targetUser: UserProfile, blocked: Boolean) {
        if (!_uiState.value.isAdmin) return
        if (targetUser.userId == _uiState.value.currentUserId) {
            _uiState.update { it.copy(statusSnackbar = "No puedes bloquear tu propia cuenta de propietario.") }
            return
        }
        viewModelScope.launch {
            repository.setUserBlockedAsAdmin(targetUser.userId, blocked)
                .onSuccess {
                    studioRepository?.logAdminActivity(
                        action = if (blocked) "block_user" else "unblock_user",
                        targetType = "user",
                        targetId = targetUser.userId,
                        summary = "${if (blocked) "Bloqueado" else "Desbloqueado"} usuario ${targetUser.email ?: targetUser.displayName}"
                    )
                    _uiState.update {
                        it.copy(
                            statusSnackbar = if (blocked) "Usuario bloqueado en reglas backend" else "Usuario desbloqueado"
                        )
                    }
                    refreshAdminData()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al cambiar estado de usuario: ${err.localizedMessage}") }
                }
        }
    }

    fun verifyAdminPayment(targetUserId: String, payment: PaymentRecord, newStatus: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.verifyOrRejectPaymentAsAdmin(targetUserId, payment, newStatus)
                .onSuccess {
                    studioRepository?.logAdminActivity(
                        action = "payment_$newStatus",
                        targetType = "payment",
                        targetId = payment.id,
                        summary = "Pago ${payment.itemType}/${payment.itemId} marcado como $newStatus"
                    )
                    _uiState.update {
                        it.copy(
                            statusSnackbar = if (newStatus == "verified") "Pago verificado y acceso activado" else "Pago marcado como $newStatus"
                        )
                    }
                    refreshAdminData()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al actualizar pago: ${err.localizedMessage}") }
                }
        }
    }

    fun saveSeriesAdmin(series: Series, isNew: Boolean) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.saveSeriesAsAdmin(series, isNew)
                .onSuccess {
                    studioRepository?.logAdminActivity(
                        action = if (isNew) "create_series" else "update_series",
                        targetType = "series",
                        targetId = series.id,
                        summary = "Guardada serie «${series.title}» (${series.status})"
                    )
                    _uiState.update { it.copy(statusSnackbar = "Serie guardada en Firestore") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al guardar serie: ${err.localizedMessage}") }
                }
        }
    }

    fun saveEpisodeAdmin(episode: Episode, isNew: Boolean) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.saveEpisodeAsAdmin(episode, isNew)
                .onSuccess {
                    studioRepository?.logAdminActivity(
                        action = if (isNew) "create_episode" else "update_episode",
                        targetType = "episode",
                        targetId = episode.id,
                        summary = "Actualizado Ep.${episode.episodeNumber} «${episode.title}»"
                    )
                    _uiState.update { it.copy(statusSnackbar = "Episodio guardado en Firestore") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al guardar episodio: ${err.localizedMessage}") }
                }
        }
    }

    fun saveMicroDramaAdmin(microdrama: MicroDrama, isNew: Boolean) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val result = microDramaRepository?.saveMicroDramaAsAdmin(microdrama, isNew)
                ?: repository.saveMicrodramaAsAdmin(microdrama, isNew)
            result.onSuccess { savedId ->
                studioRepository?.logAdminActivity(
                    action = if (isNew) "create_microdrama" else "update_microdrama",
                    targetType = "microdrama",
                    targetId = savedId,
                    summary = "Guardado MicroDrama «${microdrama.title}» (${microdrama.effectiveCategory})"
                )
                _uiState.update { it.copy(statusSnackbar = "MicroDrama guardado en Firestore (/microdramas)") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusSnackbar = "Error al guardar MicroDrama: ${err.localizedMessage}") }
            }
        }
    }

    fun deleteMicroDramaAdmin(microdramaId: String) {
        if (!_uiState.value.isAdmin) return
        val repo = microDramaRepository ?: return
        viewModelScope.launch {
            repo.deleteMicroDramaAsAdmin(microdramaId)
                .onSuccess {
                    studioRepository?.logAdminActivity(
                        action = "delete_microdrama",
                        targetType = "microdrama",
                        targetId = microdramaId,
                        summary = "Eliminado MicroDrama $microdramaId"
                    )
                    _uiState.update { it.copy(statusSnackbar = "MicroDrama eliminado de Firestore") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al eliminar MicroDrama: ${err.localizedMessage}") }
                }
        }
    }

    fun saveMonetizationAdmin(config: MonetizationConfig) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.saveMonetizationConfigAsAdmin(config)
                .onSuccess {
                    studioRepository?.logAdminActivity(
                        action = "update_monetization",
                        targetType = "config",
                        targetId = "monetization",
                        summary = "Actualizada configuración comercial (VIP mensual ${config.monthlyPriceCents}c)"
                    )
                    _uiState.update { it.copy(statusSnackbar = "Configuración de monetización guardada") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error de configuración: ${err.localizedMessage}") }
                }
        }
    }

    // --- OWNER-ONLY AI SERIES STUDIO ---

    fun observeStudioProjectEpisodes(projectId: String) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        if (studioEpisodesJobs.containsKey(projectId)) return
        val job = viewModelScope.launch {
            studioRepository.observeStudioEpisodes(projectId)
                .catch { handleStreamError("studio_eps_$projectId", it) }
                .collect { eps ->
                    _uiState.update { state ->
                        state.copy(studioEpisodesByProject = state.studioEpisodesByProject + (projectId to eps))
                    }
                }
        }
        studioEpisodesJobs[projectId] = job
    }

    fun clearAiStudioStatus() {
        _uiState.update { it.copy(aiStudioState = UiState.Success("")) }
    }

    fun createStudioSeriesWithAi(brief: StudioBrief, onCreated: (StudioProject) -> Unit = {}) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(aiStudioState = UiState.Error("Acceso exclusivo del propietario.")) }
            return
        }
        val generator = aiGenerator
        val repo = studioRepository
        if (generator == null || repo == null) {
            _uiState.update { it.copy(aiStudioState = UiState.Error("Motor Firebase AI Studio no inicializado.")) }
            return
        }
        _uiState.update { it.copy(aiStudioState = UiState.Loading) }
        viewModelScope.launch {
            generator.generateSeriesBlueprint(brief)
                .onSuccess { bp ->
                    val projectId = "studio_${System.currentTimeMillis()}"
                    val bible = SeriesBible(
                        characters = bp.characters,
                        relationships = bp.relationships,
                        locations = bp.locations,
                        chronology = bp.chronology,
                        keyEvents = bp.keyEvents,
                        secrets = bp.secrets,
                        priorEpisodesSummary = listOf("Ep. 1: ${bp.episodeOne.synopsis}"),
                        pendingPlotThreads = bp.pendingPlotThreads,
                        seasonStructure = bp.seasonStructure
                    )
                    val project = StudioProject(
                        id = projectId,
                        projectId = projectId,
                        linkedSeriesId = "series_$projectId",
                        title = bp.commercialTitle.ifBlank { brief.provisionalTitle.ifBlank { "Serie Original CHISPA" } },
                        provisionalTitle = brief.provisionalTitle,
                        genre = brief.genre.ifBlank { "Drama" },
                        targetAudience = brief.targetAudience,
                        countryMarket = brief.countryMarket,
                        language = brief.language,
                        plannedEpisodes = brief.plannedEpisodes.toLong().coerceIn(1L, 500L),
                        episodeDurationSeconds = brief.episodeDurationSeconds.toLong().coerceIn(15L, 3600L),
                        visualStyle = brief.visualStyle,
                        storyType = brief.storyType,
                        dramaticIntensity = brief.dramaticIntensity,
                        desiredEnding = brief.desiredEnding,
                        mainIdea = brief.mainIdea,
                        concept = bp.concept,
                        synopsis = bp.synopsis,
                        narrativeHook = bp.narrativeHook,
                        mainConflict = bp.mainConflict,
                        seasonArcJson = StudioSerialization.encodeSeasonArc(bp.seasonStructure),
                        seriesBibleJson = StudioSerialization.encodeBible(bible),
                        workflowStatus = StudioWorkflowStatus.IN_PRODUCTION.firestoreValue,
                        createdByUid = _uiState.value.currentUserId.orEmpty()
                    )
                    val savedProject = repo.saveStudioProject(project).getOrElse { err ->
                        _uiState.update { it.copy(aiStudioState = UiState.Error(err.localizedMessage ?: "Error al guardar proyecto")) }
                        return@launch
                    }

                    val ep1Scenes = bp.episodeOne.scenes
                    val ep1Subs = StudioSerialization.encodeSubtitlesJson(
                        StudioSerialization.buildSubtitleCuesFromScenes(ep1Scenes)
                    )
                    val ep1Draft = StudioEpisodeDraft(
                        id = "ep_1",
                        projectId = savedProject.projectId,
                        episodeNumber = 1L,
                        title = bp.episodeOne.title.ifBlank { "Episodio 1" },
                        openingHook = bp.episodeOne.openingHook,
                        cliffhanger = bp.episodeOne.cliffhanger,
                        synopsis = bp.episodeOne.synopsis,
                        durationSeconds = bp.episodeOne.durationSeconds.toLong().coerceIn(30L, 3600L),
                        premium = false,
                        coinCost = _uiState.value.monetizationConfig.defaultEpisodeCoinCost,
                        workflowStatus = StudioWorkflowStatus.DRAFT.firestoreValue,
                        scriptApproved = false,
                        subtitlesJson = ep1Subs,
                        scenesJson = StudioSerialization.encodeScenes(ep1Scenes)
                    )
                    repo.saveStudioEpisode(
                        ep1Draft,
                        versionLabel = "v1 · IA Showrunner",
                        versionNote = "Biblia inicial y Episodio 1 generados con Gemini"
                    )
                    repo.logAdminActivity(
                        action = "ai_create_series",
                        targetType = "studio_project",
                        targetId = savedProject.projectId,
                        summary = "Creada serie IA «${savedProject.title}» (${savedProject.genre})"
                    )
                    observeStudioProjectEpisodes(savedProject.projectId)
                    _uiState.update {
                        it.copy(
                            aiStudioState = UiState.Success("Serie y Biblia creadas con IA: ${savedProject.title}"),
                            statusSnackbar = "Serie «${savedProject.title}» generada en AI Series Studio"
                        )
                    }
                    onCreated(savedProject)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(aiStudioState = UiState.Error(err.localizedMessage ?: "Error generando serie con Firebase AI."))
                    }
                }
        }
    }

    fun saveStudioProjectManual(project: StudioProject) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        viewModelScope.launch {
            studioRepository.saveStudioProject(project)
                .onSuccess {
                    _uiState.update { it.copy(statusSnackbar = "Proyecto actualizado en Studio") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al guardar proyecto: ${err.localizedMessage}") }
                }
        }
    }

    fun saveStudioBible(project: StudioProject, bible: SeriesBible) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        viewModelScope.launch {
            val encoded = StudioSerialization.encodeBible(bible)
            studioRepository.saveStudioProject(project.copy(seriesBibleJson = encoded))
                .onSuccess {
                    studioRepository.logAdminActivity(
                        action = "update_bible",
                        targetType = "studio_project",
                        targetId = project.projectId,
                        summary = "Actualizada Biblia de «${project.title}»"
                    )
                    _uiState.update { it.copy(statusSnackbar = "Biblia narrativa guardada") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al guardar Biblia: ${err.localizedMessage}") }
                }
        }
    }

    fun saveExternalProviders(project: StudioProject, config: ExternalMediaProviderConfig) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        viewModelScope.launch {
            val encoded = StudioSerialization.encodeProviders(config)
            studioRepository.saveStudioProject(project.copy(externalProvidersJson = encoded))
                .onSuccess {
                    _uiState.update { it.copy(statusSnackbar = "Proveedores externos de producción guardados") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error al guardar proveedores: ${err.localizedMessage}") }
                }
        }
    }

    fun saveStudioProjectDetails(project: StudioProject) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        val cleanPoster = project.posterUrl.trim()
        if (cleanPoster.isNotBlank() && !ChispaCdnValidator.isValidHttpsUrl(cleanPoster)) {
            _uiState.update {
                it.copy(statusSnackbar = "La portada debe ser una URL HTTPS válida.")
            }
            return
        }
        viewModelScope.launch {
            studioRepository.saveStudioProject(project.copy(posterUrl = cleanPoster))
                .onSuccess {
                    _uiState.update { it.copy(statusSnackbar = "Portada y prioridad guardadas en Studio") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error guardando proyecto: ${err.localizedMessage}") }
                }
        }
    }

    fun dispatchSceneMediaJob(
        project: StudioProject,
        episode: StudioEpisodeDraft,
        scene: com.example.model.StudioScene,
        mediaKind: String
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        val providers = StudioSerialization.decodeProviders(project.externalProvidersJson)
        val targetEndpoint = when (mediaKind) {
            "image" -> providers.imageEndpoint
            "voice" -> providers.voiceEndpoint
            "music" -> providers.musicEndpoint
            else -> providers.videoEndpoint
        }
        val backendUrl = _uiState.value.monetizationConfig.backendVerifyUrl
        _uiState.update { it.copy(aiStudioState = UiState.Loading) }
        viewModelScope.launch {
            val currentScenes = StudioSerialization.decodeScenes(episode.scenesJson)
            ChispaPaymentVerifier.dispatchStudioMediaJob(
                backendVerifyUrl = backendUrl,
                user = Firebase.auth.currentUser,
                targetEndpoint = targetEndpoint,
                mediaKind = mediaKind,
                project = project,
                episode = episode,
                scene = scene
            ).onSuccess { res ->
                val returnedUrl = res.assetUrl.trim()
                val jobStatus = if (returnedUrl.isNotBlank()) "completed" else res.providerStatus.ifBlank { "queued" }
                val updatedJob = SceneMediaJobState(
                    mediaKind = mediaKind,
                    status = jobStatus,
                    jobId = res.jobId,
                    assetUrl = returnedUrl,
                    estimatedCostUsd = if (res.estimatedCostUsd > 0.0) {
                        res.estimatedCostUsd
                    } else {
                        StudioCostCatalog.estimateForMediaKind(mediaKind)
                    },
                    errorMessage = "",
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                val updatedScenes = currentScenes.map { sc ->
                    if (sc.sceneNumber == scene.sceneNumber) {
                        val remaining = sc.mediaJobs.filterNot { it.mediaKind == mediaKind }
                        sc.copy(mediaJobs = remaining + updatedJob)
                    } else {
                        sc
                    }
                }
                val shouldAttachVideo = mediaKind == "video" &&
                    episode.videoUrl.isBlank() &&
                    ChispaCdnValidator.isValidHttpsUrl(returnedUrl)
                val updatedDraft = episode.copy(
                    scenesJson = StudioSerialization.encodeScenes(updatedScenes),
                    videoUrl = if (shouldAttachVideo) returnedUrl else episode.videoUrl,
                    workflowStatus = if (shouldAttachVideo || episode.workflowStatus == StudioWorkflowStatus.DRAFT.firestoreValue) {
                        StudioWorkflowStatus.IN_PRODUCTION.firestoreValue
                    } else {
                        episode.workflowStatus
                    }
                )
                studioRepository.saveStudioEpisode(
                    updatedDraft,
                    versionLabel = if (shouldAttachVideo) "Clip API Esc.${scene.sceneNumber}" else null,
                    versionNote = if (shouldAttachVideo) {
                        "Asset real recibido desde proveedor externo (${res.jobId.ifBlank { "directo" }})"
                    } else {
                        null
                    }
                )
                val jobTag = if (res.jobId.isNotBlank()) " · Job ${res.jobId}" else ""
                _uiState.update {
                    it.copy(
                        aiStudioState = UiState.Success("${res.message}$jobTag"),
                        statusSnackbar = res.message
                    )
                }
            }.onFailure { err ->
                val errMsg = err.localizedMessage ?: "No se pudo enviar la escena al proveedor."
                val failedJob = SceneMediaJobState(
                    mediaKind = mediaKind,
                    status = "failed",
                    jobId = "",
                    assetUrl = "",
                    estimatedCostUsd = 0.0,
                    errorMessage = errMsg.take(220),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                val updatedScenes = currentScenes.map { sc ->
                    if (sc.sceneNumber == scene.sceneNumber) {
                        val remaining = sc.mediaJobs.filterNot { it.mediaKind == mediaKind }
                        sc.copy(mediaJobs = remaining + failedJob)
                    } else {
                        sc
                    }
                }
                studioRepository.saveStudioEpisode(
                    episode.copy(scenesJson = StudioSerialization.encodeScenes(updatedScenes)),
                    versionLabel = null,
                    versionNote = null
                )
                _uiState.update {
                    it.copy(
                        aiStudioState = UiState.Error(errMsg),
                        statusSnackbar = errMsg
                    )
                }
            }
        }
    }

    fun generateNextStudioEpisodeWithAi(
        project: StudioProject,
        episodeNumber: Int,
        directorNotes: String,
        allowOverwriteApproved: Boolean = false
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null || aiGenerator == null) return
        val existingEps = _uiState.value.studioEpisodesByProject[project.projectId].orEmpty()
        val existingTarget = existingEps.firstOrNull { it.episodeNumber == episodeNumber.toLong() }
        if (existingTarget != null && existingTarget.scriptApproved && !allowOverwriteApproved) {
            _uiState.update {
                it.copy(
                    aiStudioState = UiState.Error(
                        "El guion del Episodio $episodeNumber ya está APROBADO. Desbloquea o confirma explícitamente antes de sobreescribirlo."
                    )
                )
            }
            return
        }

        _uiState.update { it.copy(aiStudioState = UiState.Loading) }
        viewModelScope.launch {
            val bible = StudioSerialization.decodeBible(project.seriesBibleJson)
            aiGenerator.generateNextEpisodeScript(
                project = project,
                bible = bible,
                episodeNumber = episodeNumber,
                previousEpisodes = existingEps.filter { it.episodeNumber < episodeNumber },
                directorNotes = directorNotes
            ).onSuccess { gen ->
                val epDocId = "ep_$episodeNumber"
                val scenesJson = StudioSerialization.encodeScenes(gen.scenes)
                val subsJson = StudioSerialization.encodeSubtitlesJson(
                    StudioSerialization.buildSubtitleCuesFromScenes(gen.scenes)
                )
                val draft = StudioEpisodeDraft(
                    id = epDocId,
                    projectId = project.projectId,
                    episodeNumber = episodeNumber.toLong(),
                    title = gen.title.ifBlank { "Episodio $episodeNumber" },
                    openingHook = gen.openingHook,
                    cliffhanger = gen.cliffhanger,
                    synopsis = gen.synopsis,
                    durationSeconds = gen.durationSeconds.toLong().coerceIn(20L, 3600L),
                    premium = episodeNumber > 3,
                    coinCost = _uiState.value.monetizationConfig.defaultEpisodeCoinCost,
                    workflowStatus = StudioWorkflowStatus.DRAFT.firestoreValue,
                    scriptApproved = false,
                    subtitlesJson = subsJson,
                    scenesJson = scenesJson
                )
                studioRepository.saveStudioEpisode(
                    draft,
                    versionLabel = "IA · Ep.$episodeNumber",
                    versionNote = directorNotes.ifBlank { "Generado respetando la Biblia de la serie" }
                )
                studioRepository.appendBibleEvent(
                    project = project,
                    eventText = gen.newBibleEvent,
                    threadText = gen.newPendingThread,
                    episodeSummary = "Ep.$episodeNumber «${draft.title}»: ${draft.synopsis}"
                )
                _uiState.update {
                    it.copy(
                        aiStudioState = UiState.Success("Episodio $episodeNumber generado con coherencia de Biblia"),
                        statusSnackbar = "Guion de Ep. $episodeNumber listo en Studio"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiStudioState = UiState.Error(err.localizedMessage ?: "Error generando episodio con IA."))
                }
            }
        }
    }

    fun regenerateSceneWithAi(
        project: StudioProject,
        episode: StudioEpisodeDraft,
        sceneNumber: Int,
        instruction: String,
        allowOverwriteApproved: Boolean = false
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null || aiGenerator == null) return
        if (episode.scriptApproved && !allowOverwriteApproved) {
            _uiState.update {
                it.copy(aiStudioState = UiState.Error("Guion aprobado bloqueado. Activa autorización manual antes de regenerar escenas."))
            }
            return
        }
        _uiState.update { it.copy(aiStudioState = UiState.Loading) }
        viewModelScope.launch {
            val bible = StudioSerialization.decodeBible(project.seriesBibleJson)
            aiGenerator.regenerateScene(project, bible, episode, sceneNumber, instruction)
                .onSuccess { newScene ->
                    val currentScenes = StudioSerialization.decodeScenes(episode.scenesJson)
                    val updatedScenes = currentScenes.map {
                        if (it.sceneNumber == sceneNumber) newScene.copy(sceneNumber = sceneNumber) else it
                    }
                    val subsJson = StudioSerialization.encodeSubtitlesJson(
                        StudioSerialization.buildSubtitleCuesFromScenes(updatedScenes)
                    )
                    val updatedEp = episode.copy(
                        scenesJson = StudioSerialization.encodeScenes(updatedScenes),
                        subtitlesJson = subsJson,
                        scriptApproved = false,
                        workflowStatus = StudioWorkflowStatus.IN_PRODUCTION.firestoreValue
                    )
                    studioRepository.saveStudioEpisode(
                        updatedEp,
                        versionLabel = "Escena $sceneNumber IA",
                        versionNote = instruction.ifBlank { "Regeneración de escena $sceneNumber" }
                    )
                    loadScriptVersions(project.projectId, episode.id)
                    _uiState.update {
                        it.copy(
                            aiStudioState = UiState.Success("Escena $sceneNumber regenerada"),
                            statusSnackbar = "Escena $sceneNumber actualizada y guardada en historial"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(aiStudioState = UiState.Error(err.localizedMessage ?: "Error regenerando escena.")) }
                }
        }
    }

    fun rewriteEpisodeWithAi(
        project: StudioProject,
        episode: StudioEpisodeDraft,
        instruction: String,
        allowOverwriteApproved: Boolean = false
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null || aiGenerator == null) return
        if (episode.scriptApproved && !allowOverwriteApproved) {
            _uiState.update {
                it.copy(aiStudioState = UiState.Error("Guion aprobado bloqueado. Autoriza la modificación para reescribirlo."))
            }
            return
        }
        _uiState.update { it.copy(aiStudioState = UiState.Loading) }
        viewModelScope.launch {
            val bible = StudioSerialization.decodeBible(project.seriesBibleJson)
            aiGenerator.rewriteEpisodeConflictOrEnding(project, bible, episode, instruction)
                .onSuccess { gen ->
                    val subsJson = StudioSerialization.encodeSubtitlesJson(
                        StudioSerialization.buildSubtitleCuesFromScenes(gen.scenes)
                    )
                    val updatedEp = episode.copy(
                        title = gen.title.ifBlank { episode.title },
                        openingHook = gen.openingHook.ifBlank { episode.openingHook },
                        cliffhanger = gen.cliffhanger.ifBlank { episode.cliffhanger },
                        synopsis = gen.synopsis.ifBlank { episode.synopsis },
                        scenesJson = StudioSerialization.encodeScenes(gen.scenes),
                        subtitlesJson = subsJson,
                        scriptApproved = false,
                        workflowStatus = StudioWorkflowStatus.IN_PRODUCTION.firestoreValue
                    )
                    studioRepository.saveStudioEpisode(
                        updatedEp,
                        versionLabel = "Reescritura IA",
                        versionNote = instruction.take(200)
                    )
                    loadScriptVersions(project.projectId, episode.id)
                    _uiState.update {
                        it.copy(
                            aiStudioState = UiState.Success("Guion reescrito con IA"),
                            statusSnackbar = "Cambios aplicados y versión archivada"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(aiStudioState = UiState.Error(err.localizedMessage ?: "Error reescribiendo guion.")) }
                }
        }
    }

    fun saveStudioEpisodeDraft(
        episode: StudioEpisodeDraft,
        versionLabel: String? = null,
        versionNote: String? = null,
        allowOverwriteApproved: Boolean = false
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        val existing = _uiState.value.studioEpisodesByProject[episode.projectId]
            ?.firstOrNull { it.id == episode.id }
        if (existing?.scriptApproved == true && !allowOverwriteApproved && episode.scenesJson != existing.scenesJson) {
            _uiState.update {
                it.copy(statusSnackbar = "Guion aprobado protegido. Desbloquea primero si deseas editar las escenas.")
            }
            return
        }
        viewModelScope.launch {
            studioRepository.saveStudioEpisode(episode, versionLabel, versionNote)
                .onSuccess {
                    if (!versionLabel.isNullOrBlank()) {
                        loadScriptVersions(episode.projectId, episode.id)
                    }
                    _uiState.update { it.copy(statusSnackbar = "Cambios del episodio guardados") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusSnackbar = "Error guardando borrador: ${err.localizedMessage}") }
                }
        }
    }

    fun approveOrRejectStudioScript(episode: StudioEpisodeDraft, approved: Boolean) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        val nextStatus = if (approved) {
            StudioWorkflowStatus.PENDING_APPROVAL.firestoreValue
        } else {
            StudioWorkflowStatus.DRAFT.firestoreValue
        }
        viewModelScope.launch {
            studioRepository.saveStudioEpisode(
                episode.copy(scriptApproved = approved, workflowStatus = nextStatus),
                versionLabel = if (approved) "APROBADO" else "Rechazado a borrador",
                versionNote = if (approved) "Guion aprobado y protegido contra cambios automáticos" else "Devuelto para revisión"
            ).onSuccess {
                studioRepository.logAdminActivity(
                    action = if (approved) "approve_script" else "reject_script",
                    targetType = "studio_episode",
                    targetId = "${episode.projectId}_${episode.id}",
                    summary = "${if (approved) "Aprobado" else "Rechazado"} guion Ep.${episode.episodeNumber} «${episode.title}»"
                )
                loadScriptVersions(episode.projectId, episode.id)
                _uiState.update {
                    it.copy(statusSnackbar = if (approved) "Guion aprobado y bloqueado ante sobreescrituras" else "Guion devuelto a BORRADOR")
                }
            }
        }
    }

    fun loadScriptVersions(projectId: String, episodeDocId: String) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        viewModelScope.launch {
            studioRepository.fetchScriptVersions(projectId, episodeDocId)
                .onSuccess { versions ->
                    _uiState.update { it.copy(scriptVersions = versions) }
                }
        }
    }

    fun restoreScriptVersion(
        projectId: String,
        currentEpisode: StudioEpisodeDraft,
        version: ScriptVersionRecord
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        val restored = runCatching {
            val obj = JSONObject(version.snapshotJson)
            val scenesJson = obj.optString("scenesJson", currentEpisode.scenesJson)
            val scenes = StudioSerialization.decodeScenes(scenesJson)
            currentEpisode.copy(
                title = obj.optString("title", currentEpisode.title),
                openingHook = obj.optString("openingHook", currentEpisode.openingHook),
                cliffhanger = obj.optString("cliffhanger", currentEpisode.cliffhanger),
                synopsis = obj.optString("synopsis", currentEpisode.synopsis),
                durationSeconds = obj.optLong("durationSeconds", currentEpisode.durationSeconds),
                scenesJson = scenesJson,
                subtitlesJson = StudioSerialization.encodeSubtitlesJson(StudioSerialization.buildSubtitleCuesFromScenes(scenes)),
                scriptApproved = false,
                workflowStatus = StudioWorkflowStatus.IN_PRODUCTION.firestoreValue
            )
        }.getOrNull() ?: return

        saveStudioEpisodeDraft(
            episode = restored,
            versionLabel = "Restaurada ${version.versionLabel}",
            versionNote = "Restaurada desde historial",
            allowOverwriteApproved = true
        )
    }

    fun publishStudioEpisodeToCatalog(
        project: StudioProject,
        episode: StudioEpisodeDraft,
        publish: Boolean
    ) {
        if (!_uiState.value.isAdmin || studioRepository == null) return
        viewModelScope.launch {
            val eps = _uiState.value.studioEpisodesByProject[project.projectId].orEmpty()
            studioRepository.publishStudioEpisodeToCatalog(
                catalogRepo = repository,
                project = project,
                episodeDraft = episode,
                allProjectEpisodes = eps,
                publish = publish
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        statusSnackbar = if (publish) {
                            "Episodio ${episode.episodeNumber} publicado en el catálogo de CHISPA"
                        } else {
                            "Episodio ${episode.episodeNumber} retirado del catálogo público"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusSnackbar = "Error al publicar episodio: ${err.localizedMessage}")
                }
            }
        }
    }

    fun exportEpisodeScript(context: Context, project: StudioProject, episode: StudioEpisodeDraft) {
        val md = StudioSerialization.exportEpisodeMarkdown(project, episode)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Guion ${project.title} Ep.${episode.episodeNumber}")
            putExtra(Intent.EXTRA_TEXT, md)
        }
        val chooser = Intent.createChooser(sendIntent, "Exportar guion").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun exportProductionPackJson(context: Context, project: StudioProject, episode: StudioEpisodeDraft) {
        val jsonPack = StudioSerialization.exportProductionPackJson(project, episode)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "Pack Producción 9:16 ${project.title} Ep.${episode.episodeNumber}")
            putExtra(Intent.EXTRA_TEXT, jsonPack)
        }
        val chooser = Intent.createChooser(sendIntent, "Exportar Pack Producción JSON").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(statusSnackbar = null, authMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        billingManager?.release()
        stopCloudListeners()
        countdownJob?.cancel()
    }

    companion object {
        fun canOverwriteScript(episode: StudioEpisodeDraft, explicitAdminOverride: Boolean): Boolean =
            !episode.scriptApproved || explicitAdminOverride

        fun computeSearchResults(
            query: String,
            seriesList: List<Series>,
            episodeList: List<Episode>
        ): SearchResults {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return SearchResults()
            val q = trimmed.lowercase()

            val seriesMap = seriesList.associateBy { it.id }
            val matchedSeries = seriesList.filter {
                it.title.lowercase().contains(q) ||
                    it.description.lowercase().contains(q) ||
                    it.category.lowercase().contains(q) ||
                    it.tags.any { tag -> tag.lowercase().contains(q) }
            }
            val matchedEpisodes = episodeList
                .filter { it.visibility == "public" }
                .mapNotNull { ep ->
                    val parent = seriesMap[ep.seriesId] ?: return@mapNotNull null
                    val matches = ep.title.lowercase().contains(q) ||
                        ep.description.lowercase().contains(q) ||
                        "episodio ${ep.episodeNumber}".contains(q)
                    if (matches) parent to ep else null
                }
            val matchedCategories = (seriesList.map { it.category } + seriesList.flatMap { it.tags })
                .distinct()
                .filter { it.lowercase().contains(q) }

            return SearchResults(
                series = matchedSeries,
                episodes = matchedEpisodes,
                categories = matchedCategories
            )
        }

        fun factory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val appCtx = context.applicationContext
                return ChispaViewModel(
                    localStore = LocalChispaStore(appCtx),
                    repository = ChispaRepository(appCtx),
                    studioRepository = ChispaStudioRepository(appCtx),
                    aiGenerator = ChispaAiGenerator(),
                    microDramaRepository = MicroDramaRepository(appCtx)
                ) as T
            }
        }
    }
}
