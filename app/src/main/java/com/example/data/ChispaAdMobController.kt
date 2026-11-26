package com.example.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Production Google Mobile Ads (AdMob) + User Messaging Platform (UMP) consent controller.
 * Safely degrades in environments without Google Play Services (e.g. unit tests / emulators)
 * and only displays live ads when [MonetizationConfig.adsTestMode] is disabled.
 */
object ChispaAdMobController {
    private const val TAG = "ChispaAdMob"

    @Volatile
    private var mobileAdsInitialized = false

    @Volatile
    private var cachedInterstitial: InterstitialAd? = null

    @Volatile
    private var cachedRewarded: RewardedAd? = null

    fun ensureInitialized(context: Context) {
        if (mobileAdsInitialized) return
        runCatching {
            MobileAds.initialize(context.applicationContext) {
                mobileAdsInitialized = true
            }
        }.onFailure { err ->
            Log.w(TAG, "MobileAds.initialize skipped: ${err.localizedMessage}")
        }
    }

    fun requestUmpConsentIfRequired(
        activity: Activity,
        onConsentStatusResolved: (canRequestAds: Boolean) -> Unit
    ) {
        runCatching {
            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        if (formError != null) {
                            Log.w(TAG, "UMP form notice: ${formError.message}")
                        }
                        if (consentInfo.canRequestAds()) {
                            ensureInitialized(activity)
                        }
                        onConsentStatusResolved(consentInfo.canRequestAds())
                    }
                },
                { requestError ->
                    Log.w(TAG, "UMP update skipped: ${requestError.message}")
                    onConsentStatusResolved(
                        consentInfo.consentStatus == ConsentInformation.ConsentStatus.OBTAINED ||
                            consentInfo.consentStatus == ConsentInformation.ConsentStatus.NOT_REQUIRED
                    )
                }
            )
        }.onFailure {
            onConsentStatusResolved(false)
        }
    }

    fun isPrivacyOptionsRequired(context: Context): Boolean {
        return runCatching {
            UserMessagingPlatform.getConsentInformation(context.applicationContext)
                .privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        }.getOrDefault(false)
    }

    fun showPrivacyOptionsForm(
        activity: Activity?,
        onClosed: (canRequestAds: Boolean) -> Unit
    ) {
        if (activity == null) {
            onClosed(false)
            return
        }
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                if (formError != null) {
                    Log.w(TAG, "UMP privacy options notice: ${formError.message}")
                }
                val canRequest = UserMessagingPlatform.getConsentInformation(activity).canRequestAds()
                onClosed(canRequest)
            }
        }.onFailure {
            onClosed(false)
        }
    }

    fun preloadInterstitial(context: Context, adUnitId: String) {
        if (adUnitId.isBlank()) return
        ensureInitialized(context)
        runCatching {
            InterstitialAd.load(
                context.applicationContext,
                adUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        cachedInterstitial = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        cachedInterstitial = null
                        Log.w(TAG, "Interstitial failed to load ($adUnitId): ${error.message}")
                    }
                }
            )
        }
    }

    fun showInterstitialOrFallback(
        activity: Activity?,
        adUnitId: String,
        onShownAndDismissed: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val loaded = cachedInterstitial
        if (activity == null || loaded == null) {
            if (activity != null) preloadInterstitial(activity, adUnitId)
            onUnavailable()
            return
        }
        loaded.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                cachedInterstitial = null
                preloadInterstitial(activity, adUnitId)
                onShownAndDismissed()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                cachedInterstitial = null
                onUnavailable()
            }
        }
        loaded.show(activity)
    }

    fun preloadRewarded(context: Context, adUnitId: String) {
        if (adUnitId.isBlank()) return
        ensureInitialized(context)
        runCatching {
            RewardedAd.load(
                context.applicationContext,
                adUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        cachedRewarded = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        cachedRewarded = null
                        Log.w(TAG, "Rewarded ad failed to load ($adUnitId): ${error.message}")
                    }
                }
            )
        }
    }

    fun showRewardedAd(
        activity: Activity?,
        adUnitId: String,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val loaded = cachedRewarded
        if (activity == null || loaded == null) {
            if (activity != null) preloadRewarded(activity, adUnitId)
            onUnavailable()
            return
        }
        var rewardGranted = false
        loaded.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                cachedRewarded = null
                preloadRewarded(activity, adUnitId)
                if (!rewardGranted) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                cachedRewarded = null
                onUnavailable()
            }
        }
        loaded.show(activity) { _ ->
            rewardGranted = true
            onRewardEarned()
        }
    }
}
