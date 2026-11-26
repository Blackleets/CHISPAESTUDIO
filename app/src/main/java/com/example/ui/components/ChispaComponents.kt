package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AdBannerPayload
import com.example.data.AdDisplayRequest
import com.example.data.ChispaPlayProducts
import com.example.data.PlayProductOffer
import com.example.data.TestModeAdProvider
import com.example.model.ChispaCdnValidator
import com.example.model.ChispaCoinEconomy
import com.example.model.Episode
import com.example.model.MonetizationConfig
import com.example.model.Series
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SpeakerElena
import com.example.ui.theme.SpeakerHector
import com.example.ui.theme.SpeakerMateo
import com.example.ui.theme.SpeakerNarrator
import com.example.ui.theme.SpeakerValeria
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark

fun formatDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(java.util.Locale.US, mins, secs)
}

fun formatPriceEur(cents: Long): String {
    val euros = cents / 100
    val rem = kotlin.math.abs(cents % 100)
    return "%d,%02d €".format(java.util.Locale.US, euros, rem)
}

fun speakerColorFor(key: String): Color = when (key.lowercase()) {
    "elena" -> SpeakerElena
    "mateo" -> SpeakerMateo
    "valeria" -> SpeakerValeria
    "hector" -> SpeakerHector
    else -> SpeakerNarrator
}

@Composable
fun SeriesPosterImage(
    series: Series,
    modifier: Modifier = Modifier
) {
    val url = series.posterUrl
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = stringResource(R.string.poster_cd, series.title),
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        val resId = when (series.posterKey) {
            "img_poster_cenizas" -> R.drawable.img_poster_cenizas
            "img_poster_marido_millonario" -> R.drawable.img_poster_marido_millonario
            "img_poster_venganza_nuera" -> R.drawable.img_poster_venganza_nuera
            else -> R.drawable.img_poster_cenizas
        }
        Image(
            painter = painterResource(id = resId),
            contentDescription = stringResource(R.string.poster_cd, series.title),
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun ChispaStatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun TestAdBanner(
    config: MonetizationConfig,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier,
    placementId: String = "chispa_banner_catalog",
    onBannerDisplayed: (String) -> Unit = {},
    bannerPayload: AdBannerPayload = remember(config, placementId) {
        TestModeAdProvider().buildBannerPayload(placementId, config)
    }
) {
    LaunchedEffect(placementId) {
        onBannerDisplayed(placementId)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
        border = BorderStroke(
            1.dp,
            if (bannerPayload.isTestMode) VipGold.copy(alpha = 0.45f) else NoirBorder
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .testTag("test_ad_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChispaStatusBadge(
                    text = bannerPayload.badgeLabel,
                    containerColor = VipGoldDark,
                    contentColor = VipGold
                )
                Text(
                    text = if (bannerPayload.isTestMode) "TEST · ${bannerPayload.placementId}" else "AdMob",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bannerPayload.isTestMode) AmberWarning else SilverMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!bannerPayload.isTestMode) {
                val context = LocalContext.current
                var adFailed by remember(bannerPayload.adUnitId) { mutableStateOf(false) }
                val liveAdView = remember(context, bannerPayload.adUnitId) {
                    runCatching {
                        AdView(context).apply {
                            setAdSize(AdSize.BANNER)
                            adUnitId = bannerPayload.adUnitId
                            adListener = object : com.google.android.gms.ads.AdListener() {
                                override fun onAdFailedToLoad(error: com.google.android.gms.ads.LoadAdError) {
                                    adFailed = true
                                }
                            }
                            loadAd(AdRequest.Builder().build())
                        }
                    }.getOrNull()
                }
                DisposableEffect(liveAdView) {
                    onDispose {
                        runCatching { liveAdView?.destroy() }
                    }
                }
                if (liveAdView != null && !adFailed) {
                    AndroidView(
                        factory = { liveAdView },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onUpgradeClick,
                        modifier = Modifier.testTag("banner_remove_ads_button")
                    ) {
                        Text(stringResource(R.string.ad_banner_remove_ads_vip), color = VipGold, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VipGoldDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = stringResource(R.string.ad_banner_test_cd),
                            tint = VipGold
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = bannerPayload.headline,
                            style = MaterialTheme.typography.labelLarge,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = bannerPayload.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.ad_banner_test_unit, bannerPayload.adUnitId),
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onUpgradeClick,
                        modifier = Modifier.testTag("banner_remove_ads_button")
                    ) {
                        Text(stringResource(R.string.ad_banner_no_ads), color = CrispWhite, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun InterstitialAdDialog(
    ad: AdDisplayRequest,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianBg,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, NoirBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .testTag("interstitial_ad_dialog")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChispaStatusBadge(
                        text = if (ad.isTestMode) {
                            stringResource(R.string.ad_interstitial_test_badge)
                        } else {
                            stringResource(R.string.ad_interstitial_live_badge)
                        },
                        containerColor = VipGoldDark,
                        contentColor = VipGold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_interstitial_ad_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.ad_interstitial_close_cd),
                            tint = CrispWhite
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                            Brush.linearGradient(
                                listOf(ChispaRed.copy(alpha = 0.28f), NoirSurfaceElevated)
                            )
                        )
                        .border(1.dp, ChispaRed.copy(alpha = 0.4f), MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = VipGold,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = ad.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        Text(
                            text = "${ad.triggerReason} · ${ad.providerName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                }

                Text(
                    text = ad.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMuted
                )

                Text(
                    text = stringResource(R.string.ad_interstitial_unit_placement, ad.adUnitId, ad.placementId),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dismiss_interstitial_ad_cta")
                ) {
                    Text(stringResource(R.string.ad_interstitial_continue_cta), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PremiumPaywallDialog(
    lockedEpisode: Episode?,
    config: MonetizationConfig,
    isSignedIn: Boolean,
    playOffers: Map<String, PlayProductOffer> = emptyMap(),
    hasPendingVerification: Boolean = false,
    coinBalance: Long = 0L,
    episodeCoinCost: Long = 20L,
    rewardedAdsRemainingToday: Int = 5,
    onSignInClick: () -> Unit,
    onUnlockWithTestAd: (String) -> Unit,
    onUnlockWithCoins: ((Episode) -> Unit)? = null,
    onOpenCheckIn: (() -> Unit)? = null,
    onRequestPayment: (itemType: String, itemId: String, amountCents: Long) -> Unit,
    onOpenStripeCheckout: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val monthlyDisplayPrice = playOffers[ChispaPlayProducts.MONTHLY_VIP_ID]?.formattedPrice
        ?: formatPriceEur(config.monthlyPriceCents)
    val annualDisplayPrice = playOffers[ChispaPlayProducts.ANNUAL_VIP_ID]?.formattedPrice
        ?: formatPriceEur(config.annualPriceCents)
    val episodeDisplayPrice = playOffers[ChispaPlayProducts.SINGLE_EPISODE_ID]?.formattedPrice
        ?: formatPriceEur(config.singleEpisodePriceCents)
    val monthlyYearCents = (config.monthlyPriceCents * 12L).coerceAtLeast(1L)
    val annualSavingsPct = (((monthlyYearCents - config.annualPriceCents).toDouble() / monthlyYearCents.toDouble()) * 100.0)
        .toInt()
        .coerceIn(0, 90)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = NoirSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("premium_paywall_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = VipGold)
                        Text(
                            text = stringResource(R.string.paywall_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = VipGold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = SilverMuted)
                    }
                }

                // Coin wallet quick summary + Check-in shortcut
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = VipGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.paywall_balance, coinBalance),
                                style = MaterialTheme.typography.labelLarge,
                                color = CrispWhite
                            )
                        }
                        if (onOpenCheckIn != null) {
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenCheckIn()
                                },
                                modifier = Modifier.testTag("paywall_checkin_button")
                            ) {
                                Text(stringResource(R.string.paywall_free_checkin), color = VipGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (lockedEpisode != null) {
                    Text(
                        text = stringResource(R.string.paywall_episode_heading, lockedEpisode.episodeNumber, lockedEpisode.title),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )

                    if (onUnlockWithCoins != null) {
                        Button(
                            onClick = {
                                onUnlockWithCoins(lockedEpisode)
                                if (coinBalance >= episodeCoinCost) onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VipGold,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("unlock_with_coins_button")
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (coinBalance >= episodeCoinCost) {
                                    stringResource(R.string.paywall_unlock_coins, episodeCoinCost)
                                } else {
                                    stringResource(R.string.paywall_use_coins_insufficient, episodeCoinCost, coinBalance)
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (config.adsTestMode || config.rewardedAdsEnabled) {
                        OutlinedButton(
                            onClick = {
                                onUnlockWithTestAd(lockedEpisode.id)
                                if (rewardedAdsRemainingToday > 0) onDismiss()
                            },
                            enabled = rewardedAdsRemainingToday > 0,
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("unlock_with_test_ad_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = AmberWarning)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    rewardedAdsRemainingToday <= 0 -> stringResource(R.string.paywall_ad_limit_reached)
                                    config.adsTestMode -> stringResource(R.string.paywall_unlock_test_ad, rewardedAdsRemainingToday)
                                    else -> stringResource(R.string.paywall_unlock_rewarded_ad, rewardedAdsRemainingToday)
                                },
                                color = if (rewardedAdsRemainingToday > 0) AmberWarning else SilverMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (isSignedIn) {
                                onRequestPayment("episode", lockedEpisode.id, config.singleEpisodePriceCents)
                            } else {
                                onSignInClick()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("unlock_single_episode_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.paywall_unlock_single_episode, episodeDisplayPrice))
                    }
                    HorizontalDivider(color = NoirBorder)
                }

                if (hasPendingVerification) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = VipGoldDark),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = stringResource(R.string.paywall_pending_verification),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VipGold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Plan Mensual
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, ChispaRed.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.paywall_monthly_title), style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(stringResource(R.string.paywall_monthly_price, monthlyDisplayPrice), style = MaterialTheme.typography.titleMedium, color = VipGold)
                        }
                        Text(
                            stringResource(R.string.paywall_monthly_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                        Button(
                            onClick = {
                                if (isSignedIn) {
                                    onRequestPayment("subscription", "monthly", config.monthlyPriceCents)
                                } else {
                                    onSignInClick()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_monthly_plan_button")
                        ) {
                            Text(
                                if (isSignedIn) {
                                    stringResource(R.string.paywall_monthly_cta, monthlyDisplayPrice)
                                } else {
                                    stringResource(R.string.paywall_sign_in_to_subscribe)
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Plan Anual
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.paywall_annual_title), style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(stringResource(R.string.paywall_annual_price, annualDisplayPrice), style = MaterialTheme.typography.titleMedium, color = VipGold)
                        }
                        Text(
                            if (annualSavingsPct > 0) {
                                stringResource(R.string.paywall_annual_savings, annualSavingsPct)
                            } else {
                                stringResource(R.string.paywall_annual_desc_default)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                        OutlinedButton(
                            onClick = {
                                if (isSignedIn) {
                                    onRequestPayment("subscription", "annual", config.annualPriceCents)
                                } else {
                                    onSignInClick()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_annual_plan_button")
                        ) {
                            Text(
                                if (isSignedIn) {
                                    stringResource(R.string.paywall_annual_cta, annualDisplayPrice)
                                } else {
                                    stringResource(R.string.paywall_sign_in_to_subscribe)
                                }
                            )
                        }
                    }
                }

                // Recargar Chispas (Coin Packs INAPP)
                Text(
                    text = stringResource(R.string.paywall_recharge_coins),
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChispaCoinEconomy.coinPacks.forEach { pack ->
                        val packDisplayPrice = playOffers[pack.playProductId]?.formattedPrice
                            ?: formatPriceEur(pack.fallbackPriceCents)
                        OutlinedButton(
                            onClick = {
                                if (isSignedIn) {
                                    onRequestPayment("coins", pack.itemId, pack.fallbackPriceCents)
                                } else {
                                    onSignInClick()
                                }
                            },
                            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("buy_coins_${pack.itemId}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${pack.title} · ${pack.bonusLabel}",
                                    color = CrispWhite,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = packDisplayPrice,
                                    color = VipGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Optional Stripe Checkout Web Option (when configured in Admin)
                if (config.stripeConfigured && ChispaCdnValidator.isValidHttpsUrl(config.stripeCheckoutUrl) && onOpenStripeCheckout != null) {
                    OutlinedButton(
                        onClick = {
                            if (isSignedIn) {
                                onOpenStripeCheckout()
                            } else {
                                onSignInClick()
                            }
                        },
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stripe_checkout_button")
                    ) {
                        Text(
                            if (isSignedIn) {
                                stringResource(R.string.paywall_stripe_cta)
                            } else {
                                stringResource(R.string.paywall_stripe_sign_in)
                            },
                            color = CrispWhite
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.paywall_billing_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
fun DailyCheckInDialog(
    coinBalance: Long,
    currentStreak: Int,
    canClaimToday: Boolean,
    onClaimToday: () -> Unit,
    onOpenStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val nextDay = if (canClaimToday) ((currentStreak % 7) + 1) else currentStreak.coerceIn(1, 7)
    val nextReward = ChispaCoinEconomy.coinsForDayStreak(nextDay)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = NoirSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_checkin_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Redeem, contentDescription = null, tint = VipGold)
                        Text(stringResource(R.string.checkin_title), style = MaterialTheme.typography.titleLarge, color = VipGold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = SilverMuted)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.checkin_balance, coinBalance),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )
                    ChispaStatusBadge(
                        text = stringResource(R.string.checkin_streak_badge, currentStreak),
                        containerColor = VipGoldDark,
                        contentColor = VipGold
                    )
                }

                Text(
                    text = stringResource(R.string.checkin_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMuted
                )

                // 7-day ladder in two neat rows (4 + 3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1..4, 5..7).forEach { range ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            range.forEach { day ->
                                val reward = ChispaCoinEconomy.coinsForDayStreak(day)
                                val completed = if (canClaimToday) day <= (currentStreak % 7) else day <= currentStreak.coerceAtMost(7)
                                val isToday = canClaimToday && day == nextDay
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isToday -> VipGoldDark
                                            completed -> EmeraldSuccess.copy(alpha = 0.14f)
                                            else -> NoirSurfaceElevated
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isToday -> VipGold
                                            completed -> EmeraldSuccess.copy(alpha = 0.6f)
                                            else -> NoirBorder
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.checkin_day_label, day),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isToday) VipGold else SilverMuted
                                        )
                                        if (completed) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = stringResource(R.string.checkin_completed_cd),
                                                tint = EmeraldSuccess,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "+$reward",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isToday) VipGold else CrispWhite
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onClaimToday,
                    enabled = canClaimToday,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChispaRed,
                        contentColor = CrispWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_checkin_button")
                ) {
                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (canClaimToday) {
                            stringResource(R.string.checkin_claim_cta, nextReward)
                        } else {
                            stringResource(R.string.checkin_claimed_today)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenStore()
                    },
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("checkin_open_store_button")
                ) {
                    Text(stringResource(R.string.checkin_open_store), color = VipGold)
                }
            }
        }
    }
}

@Composable
fun LegalPrivacyDialog(
    initialGdprConsent: Boolean,
    initialAnalyticsOptIn: Boolean,
    privacyPolicyUrl: String = "",
    termsOfServiceUrl: String = "",
    showAdConsentButton: Boolean = false,
    onManageAdConsent: () -> Unit = {},
    onSaveConsent: (Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var gdprAccepted by remember(initialGdprConsent) { mutableStateOf(initialGdprConsent) }
    var analyticsOptIn by remember(initialAnalyticsOptIn) { mutableStateOf(initialAnalyticsOptIn) }
    val uriHandler = LocalUriHandler.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = NoirSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, NoirBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("legal_privacy_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = EmeraldSuccess)
                        Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = SilverMuted)
                    }
                }

                Text(
                    stringResource(R.string.privacy_regulation_heading),
                    style = MaterialTheme.typography.labelLarge,
                    color = VipGold
                )
                Text(
                    stringResource(R.string.privacy_bullets),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMuted
                )

                if (ChispaCdnValidator.isValidHttpsUrl(privacyPolicyUrl)) {
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri(privacyPolicyUrl.trim()) } },
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("privacy_policy_link_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = VipGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_policy_link), color = CrispWhite)
                    }
                }

                if (ChispaCdnValidator.isValidHttpsUrl(termsOfServiceUrl)) {
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri(termsOfServiceUrl.trim()) } },
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("terms_of_service_link_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = VipGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_terms_link), color = CrispWhite)
                    }
                }

                HorizontalDivider(color = NoirBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.privacy_consent_title), style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        Text(stringResource(R.string.privacy_consent_desc), style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                    }
                    Switch(
                        checked = gdprAccepted,
                        onCheckedChange = { gdprAccepted = it },
                        modifier = Modifier.testTag("gdpr_consent_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.privacy_analytics_title), style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        Text(stringResource(R.string.privacy_analytics_desc), style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                    }
                    Switch(
                        checked = analyticsOptIn,
                        onCheckedChange = { analyticsOptIn = it },
                        modifier = Modifier.testTag("analytics_opt_in_switch")
                    )
                }

                if (showAdConsentButton) {
                    OutlinedButton(
                        onClick = onManageAdConsent,
                        border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("manage_ad_consent_button")
                    ) {
                        Text(stringResource(R.string.privacy_manage_ads), color = VipGold)
                    }
                }

                Button(
                    onClick = {
                        onSaveConsent(gdprAccepted, analyticsOptIn)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_privacy_button")
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.privacy_save_preferences), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ReportContentDialog(
    targetTitle: String,
    onSubmit: (reason: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    val reasonInappropriate = stringResource(R.string.report_reason_inappropriate)
    val reasonCopyright = stringResource(R.string.report_reason_copyright)
    val reasonTechnical = stringResource(R.string.report_reason_technical)
    val reasonSpam = stringResource(R.string.report_reason_spam)
    val reasonOptions = listOf(
        "report_reason_inappropriate" to reasonInappropriate,
        "report_reason_copyright" to reasonCopyright,
        "report_reason_technical" to reasonTechnical,
        "report_reason_spam" to reasonSpam
    )
    var selectedReason by remember { mutableStateOf(reasonInappropriate) }
    var details by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = NoirSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, NoirBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .testTag("report_content_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = null, tint = AmberWarning)
                        Text(
                            text = stringResource(R.string.report_dialog_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = SilverMuted)
                    }
                }

                Text(
                    text = stringResource(R.string.report_dialog_subtitle, targetTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SilverMuted
                )

                reasonOptions.forEach { (tag, label) ->
                    val isSelected = selectedReason == label
                    OutlinedButton(
                        onClick = { selectedReason = label },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) ChispaRed else NoirBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(tag)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) VipGold else CrispWhite,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(400) },
                    label = { Text(stringResource(R.string.report_details_label)) },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input")
                )

                    Button(
                        onClick = {
                            onSubmit(selectedReason, details.trim())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("report_submit_button")
                    ) {
                        Text(stringResource(R.string.report_submit_cta), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

