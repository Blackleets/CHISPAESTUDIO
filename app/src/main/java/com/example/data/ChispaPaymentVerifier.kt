package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.AnalyticsSummary
import com.example.model.ChispaCdnValidator
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface BackendVerifyResult {
    data class Verified(val entitlement: String) : BackendVerifyResult
    data object Unconfigured : BackendVerifyResult
    data class Pending(val reason: String) : BackendVerifyResult
    data class Error(val message: String) : BackendVerifyResult
}

data class StudioMediaDispatchResult(
    val dispatched: Boolean,
    val assetUrl: String = "",
    val jobId: String = "",
    val providerStatus: String = "",
    val message: String = "",
    val estimatedCostUsd: Double = 0.0
)

data class RewardedSyncResult(
    val unlocked: Boolean,
    val rewardedAdsWatchedToday: Int,
    val dailyLimit: Int
)

/**
 * Bridges completed Google Play Billing receipts, wallet transactions, rewarded-ad unlocks,
 * server analytics aggregation, and Studio dispatches with CHISPA Cloud Functions using both
 * Firebase Auth ID tokens and Firebase App Check tokens.
 */
object ChispaPaymentVerifier {

    private suspend fun fetchAppCheckToken(): String? = runCatching {
        FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
    }.getOrNull()

    suspend fun verifyPlayPurchaseWithBackend(
        backendVerifyUrl: String,
        user: FirebaseUser?,
        packageName: String,
        receipt: PlayPurchaseReceipt,
        paymentId: String
    ): BackendVerifyResult = withContext(Dispatchers.IO) {
        val cleanUrl = backendVerifyUrl.trim()
        if (cleanUrl.isBlank() || !ChispaCdnValidator.isValidHttpsUrl(cleanUrl)) {
            return@withContext BackendVerifyResult.Unconfigured
        }
        val idToken = try {
            user?.getIdToken(false)?.await()?.token
        } catch (_: Exception) {
            null
        }
        if (idToken.isNullOrBlank()) {
            return@withContext BackendVerifyResult.Pending("Token de sesión no disponible aún para verificación inmediata.")
        }
        val appCheckToken = fetchAppCheckToken()

        val payload = JSONObject().apply {
            put("packageName", packageName)
            put("productId", receipt.productId)
            put("purchaseToken", receipt.purchaseToken)
            put("itemType", receipt.itemType)
            put("itemId", receipt.itemId)
            put("amountCents", receipt.amountCents)
            put("paymentId", paymentId)
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $idToken")
                if (!appCheckToken.isNullOrBlank()) {
                    setRequestProperty("X-Firebase-AppCheck", appCheckToken)
                }
            }
            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            if (code in 200..299) {
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (json != null && json.optBoolean("verified", false)) {
                    BackendVerifyResult.Verified(json.optString("entitlement", receipt.itemType))
                } else {
                    BackendVerifyResult.Pending(json?.optString("message", "Pendiente de liquidación") ?: "Pendiente de liquidación")
                }
            } else {
                ChispaTelemetry.recordNonFatal("billing_verify", "HTTP $code during Play purchase verification")
                BackendVerifyResult.Error("Verificación HTTP $code: ${body.take(120)}")
            }
        } catch (e: Exception) {
            ChispaTelemetry.recordNonFatal("billing_verify", "Failed connecting to Play verification backend", e)
            BackendVerifyResult.Error(e.localizedMessage ?: "Error al conectar con backend de verificación")
        } finally {
            conn?.disconnect()
        }
    }

    fun openStripeCheckoutUrl(context: Context, rawUrl: String, uid: String?): Boolean {
        val clean = rawUrl.trim()
        if (!ChispaCdnValidator.isValidHttpsUrl(clean)) return false
        val uriBuilder = Uri.parse(clean).buildUpon()
        if (!uid.isNullOrBlank() && !clean.contains("client_reference_id=")) {
            uriBuilder.appendQueryParameter("client_reference_id", uid)
        }
        val intent = Intent(Intent.ACTION_VIEW, uriBuilder.build()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun deriveEndpointUrl(backendVerifyUrl: String, functionName: String): String? {
        val clean = backendVerifyUrl.trim()
        if (!ChispaCdnValidator.isValidHttpsUrl(clean)) return null
        if (clean.endsWith("/")) {
            return clean + functionName
        }
        val slashIdx = clean.lastIndexOf('/')
        if (slashIdx <= "https://".length) return "$clean/$functionName"
        return clean.substring(0, slashIdx + 1) + functionName
    }

    suspend fun claimCloudDailyCheckIn(
        backendVerifyUrl: String,
        user: FirebaseUser?
    ): Result<Pair<Long, Int>> = withContext(Dispatchers.IO) {
        val endpoint = deriveEndpointUrl(backendVerifyUrl, "claimDailyCheckIn")
            ?: return@withContext Result.failure(IllegalStateException("Endpoint no configurado"))
        val idToken = runCatching { user?.getIdToken(false)?.await()?.token }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Sesión no autenticada"))
        val appCheckToken = fetchAppCheckToken()
        postAuthedJson(endpoint, idToken, appCheckToken, JSONObject()).map { json ->
            json.optLong("grantedCoins", 0L) to json.optInt("checkInStreak", 1)
        }
    }

    suspend fun spendCloudCoinsForEpisode(
        backendVerifyUrl: String,
        user: FirebaseUser?,
        episodeId: String,
        @Suppress("UNUSED_PARAMETER") coinCost: Long = 0L
    ): Result<Long> = withContext(Dispatchers.IO) {
        val endpoint = deriveEndpointUrl(backendVerifyUrl, "unlockEpisodeWithCoins")
            ?: return@withContext Result.failure(IllegalStateException("Endpoint no configurado"))
        val idToken = runCatching { user?.getIdToken(false)?.await()?.token }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Sesión no autenticada"))
        val appCheckToken = fetchAppCheckToken()
        val payload = JSONObject().apply {
            put("episodeId", episodeId)
        }
        postAuthedJson(endpoint, idToken, appCheckToken, payload).map { json ->
            json.optLong("coinBalance", 0L)
        }
    }

    suspend fun syncCloudRewardedAdUnlock(
        backendVerifyUrl: String,
        user: FirebaseUser?,
        episodeId: String
    ): Result<RewardedSyncResult> = withContext(Dispatchers.IO) {
        val endpoint = deriveEndpointUrl(backendVerifyUrl, "syncRewardedAdUnlock")
            ?: return@withContext Result.failure(IllegalStateException("Endpoint no configurado"))
        val idToken = runCatching { user?.getIdToken(false)?.await()?.token }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Sesión no autenticada"))
        val appCheckToken = fetchAppCheckToken()
        val payload = JSONObject().apply {
            put("episodeId", episodeId)
        }
        postAuthedJson(endpoint, idToken, appCheckToken, payload).map { json ->
            RewardedSyncResult(
                unlocked = json.optBoolean("unlocked", true),
                rewardedAdsWatchedToday = json.optInt("rewardedAdsWatchedToday", 1),
                dailyLimit = json.optInt("dailyLimit", 5)
            )
        }
    }

    suspend fun fetchServerAnalyticsSummary(
        backendVerifyUrl: String,
        user: FirebaseUser?
    ): Result<AnalyticsSummary> = withContext(Dispatchers.IO) {
        val endpoint = deriveEndpointUrl(backendVerifyUrl, "getAdminAnalyticsSummary")
            ?: return@withContext Result.failure(IllegalStateException("Endpoint no configurado"))
        val idToken = runCatching { user?.getIdToken(false)?.await()?.token }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Sesión no autenticada"))
        val appCheckToken = fetchAppCheckToken()
        postAuthedJson(endpoint, idToken, appCheckToken, JSONObject()).map { json ->
            parseAnalyticsSummaryJson(json)
        }
    }

    internal fun parseAnalyticsSummaryJson(json: JSONObject): AnalyticsSummary {
        val retentionObj = json.optJSONObject("retentionByEpisode")
        val retentionMap = buildMap<Long, Int> {
            if (retentionObj != null) {
                retentionObj.keys().forEach { key ->
                    key.toLongOrNull()?.let { epNum ->
                        put(epNum, retentionObj.optInt(key, 0))
                    }
                }
            }
        }.toSortedMap()

        val popularObj = json.optJSONObject("popularSeriesMap")
        val popularList = buildList {
            if (popularObj != null) {
                popularObj.keys().forEach { key ->
                    add(key to popularObj.optInt(key, 0))
                }
            }
        }.sortedByDescending { it.second }

        val revenueObj = json.optJSONObject("revenueBySeriesMap")
        val revenueList = buildList {
            if (revenueObj != null) {
                revenueObj.keys().forEach { key ->
                    add(key to revenueObj.optLong(key, 0L))
                }
            }
        }.sortedByDescending { it.second }

        return AnalyticsSummary(
            registeredUsers = json.optInt("registeredUsers", 0),
            activeUsers = json.optInt("activeUsers", 0),
            subscribersCount = json.optInt("subscribersCount", 0),
            blockedUsersCount = json.optInt("blockedUsersCount", 0),
            totalPlaybacks = json.optInt("totalPlaybacks", 0),
            completedEpisodes = json.optInt("completedEpisodes", 0),
            averageWatchSeconds = json.optInt("averageWatchSeconds", 0),
            totalWatchSeconds = json.optLong("totalWatchSeconds", 0L),
            abandonCount = json.optInt("abandonCount", 0),
            premiumConversions = json.optInt("premiumConversions", 0),
            conversionRatePct = json.optDouble("conversionRatePct", 0.0),
            coinPurchasesCount = json.optInt("coinPurchasesCount", 0),
            verifiedRevenueCents = json.optLong("verifiedRevenueCents", 0L),
            retentionByEpisode = retentionMap,
            popularSeriesIds = popularList,
            revenueBySeries = revenueList
        )
    }

    suspend fun dispatchStudioMediaJob(
        backendVerifyUrl: String,
        user: FirebaseUser?,
        targetEndpoint: String,
        mediaKind: String,
        project: com.example.model.StudioProject,
        episode: com.example.model.StudioEpisodeDraft,
        scene: com.example.model.StudioScene
    ): Result<StudioMediaDispatchResult> = withContext(Dispatchers.IO) {
        val endpoint = deriveEndpointUrl(backendVerifyUrl, "dispatchStudioMediaJob")
            ?: return@withContext Result.failure(IllegalStateException("Configura primero la URL base de Cloud Functions en Monetización."))
        if (!ChispaCdnValidator.isValidHttpsUrl(targetEndpoint)) {
            return@withContext Result.failure(IllegalStateException("Configura un endpoint HTTPS válido en APIs Media para este tipo de archivo ($mediaKind)."))
        }
        val idToken = runCatching { user?.getIdToken(false)?.await()?.token }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Sesión no autenticada."))
        val appCheckToken = fetchAppCheckToken()
        val dialoguesArray = org.json.JSONArray().apply {
            scene.dialogues.forEach { d ->
                put(
                    JSONObject().apply {
                        put("speaker", d.speaker)
                        put("emotion", d.emotion)
                        put("text", d.text)
                    }
                )
            }
        }
        val payload = JSONObject().apply {
            put("targetEndpoint", targetEndpoint.trim())
            put("mediaKind", mediaKind)
            put("projectId", project.projectId)
            put("seriesTitle", project.title.ifBlank { project.provisionalTitle })
            put("episodeNumber", episode.episodeNumber)
            put("sceneNumber", scene.sceneNumber)
            put("durationSeconds", scene.estimatedSeconds)
            put("shotType", scene.shotType)
            put("cameraMovement", scene.cameraMovement)
            put("musicAndAmbiance", scene.musicAndAmbiance)
            put("visualPrompt", scene.visualPrompt)
            put("audioPrompt", scene.audioPrompt)
            put("dialogues", dialoguesArray)
        }
        postAuthedJson(endpoint, idToken, appCheckToken, payload).map { json ->
            val fallbackCost = com.example.model.StudioCostCatalog.estimateForMediaKind(mediaKind)
            val cost = json.optDouble("estimatedCostUsd", fallbackCost).let {
                if (it.isNaN() || it < 0.0) fallbackCost else it
            }
            StudioMediaDispatchResult(
                dispatched = json.optBoolean("dispatched", false),
                assetUrl = json.optString("assetUrl", ""),
                jobId = json.optString("jobId", ""),
                providerStatus = json.optString("providerStatus", ""),
                message = json.optString("message", "Trabajo enviado al proveedor audiovisual."),
                estimatedCostUsd = cost
            )
        }
    }

    private fun postAuthedJson(
        endpoint: String,
        idToken: String,
        appCheckToken: String?,
        payload: JSONObject
    ): Result<JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $idToken")
                if (!appCheckToken.isNullOrBlank()) {
                    setRequestProperty("X-Firebase-AppCheck", appCheckToken)
                }
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
            if (code in 200..299) {
                Result.success(json)
            } else {
                Result.failure(IllegalStateException(json.optString("error", "HTTP $code")))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
