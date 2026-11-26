package com.example.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * Canonical Google Play Console product IDs for CHISPA.
 * Create these IDs in Google Play Console before enabling live billing.
 */
object ChispaPlayProducts {
    const val MONTHLY_VIP_ID = "chispa_vip_monthly"
    const val ANNUAL_VIP_ID = "chispa_vip_annual"
    const val SINGLE_EPISODE_ID = "chispa_episode_unlock"
    const val COINS_100_ID = "chispa_coins_100"
    const val COINS_500_ID = "chispa_coins_500"
    const val COINS_1200_ID = "chispa_coins_1200"

    fun playProductFor(itemType: String, itemId: String): Pair<String, String> = when {
        itemType == "subscription" && itemId == "annual" ->
            ANNUAL_VIP_ID to BillingClient.ProductType.SUBS
        itemType == "subscription" ->
            MONTHLY_VIP_ID to BillingClient.ProductType.SUBS
        itemType == "coins" && itemId == "coins_1200" ->
            COINS_1200_ID to BillingClient.ProductType.INAPP
        itemType == "coins" && itemId == "coins_500" ->
            COINS_500_ID to BillingClient.ProductType.INAPP
        itemType == "coins" ->
            COINS_100_ID to BillingClient.ProductType.INAPP
        else ->
            SINGLE_EPISODE_ID to BillingClient.ProductType.INAPP
    }
}

data class PlayProductOffer(
    val productId: String,
    val formattedPrice: String,
    val billingPeriod: String = ""
)

data class PlayPurchaseReceipt(
    val productId: String,
    val purchaseToken: String,
    val orderId: String?,
    val itemType: String,
    val itemId: String,
    val amountCents: Long,
    val isAcknowledged: Boolean = false
)

sealed interface PlayBillingEvent {
    data class PurchaseSubmittedForVerification(val receipt: PlayPurchaseReceipt) : PlayBillingEvent
    data object Cancelled : PlayBillingEvent
    data class PendingSettlement(val productId: String) : PlayBillingEvent
    data class PlayStoreUnavailableOrUnconfigured(val reason: String) : PlayBillingEvent
    data class Error(val message: String) : PlayBillingEvent
}

/**
 * Real Google Play Billing Library (billing-ktx) bridge for CHISPA.
 * Never activates VIP entitlements locally without server-side RTDN / Play Developer API verification:
 * every completed Play purchase sends its full [purchaseToken] to Firestore + backend verification endpoint.
 */
class ChispaBillingManager(
    context: Context,
    private val onEvent: (PlayBillingEvent) -> Unit
) : PurchasesUpdatedListener {

    private val pendingContextByProductId = mutableMapOf<String, Triple<String, String, Long>>() // productId -> (itemType, itemId, amountCents)

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun queryCatalogPrices(onOffersLoaded: (Map<String, PlayProductOffer>) -> Unit) {
        connectAndRun(
            onReady = {
                val collected = mutableMapOf<String, PlayProductOffer>()
                val subsParams = QueryProductDetailsParams.newBuilder()
                    .setProductList(
                        listOf(
                            QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(ChispaPlayProducts.MONTHLY_VIP_ID)
                                .setProductType(BillingClient.ProductType.SUBS)
                                .build(),
                            QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(ChispaPlayProducts.ANNUAL_VIP_ID)
                                .setProductType(BillingClient.ProductType.SUBS)
                                .build()
                        )
                    )
                    .build()

                billingClient.queryProductDetailsAsync(subsParams) { subResult, subDetails ->
                    if (subResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        subDetails.forEach { detail ->
                            val pricingPhase = detail.subscriptionOfferDetails
                                ?.firstOrNull()
                                ?.pricingPhases
                                ?.pricingPhaseList
                                ?.firstOrNull()
                            if (pricingPhase != null) {
                                collected[detail.productId] = PlayProductOffer(
                                    productId = detail.productId,
                                    formattedPrice = pricingPhase.formattedPrice,
                                    billingPeriod = pricingPhase.billingPeriod
                                )
                            }
                        }
                    }

                    val inAppParams = QueryProductDetailsParams.newBuilder()
                        .setProductList(
                            listOf(
                                QueryProductDetailsParams.Product.newBuilder()
                                    .setProductId(ChispaPlayProducts.SINGLE_EPISODE_ID)
                                    .setProductType(BillingClient.ProductType.INAPP)
                                    .build(),
                                QueryProductDetailsParams.Product.newBuilder()
                                    .setProductId(ChispaPlayProducts.COINS_100_ID)
                                    .setProductType(BillingClient.ProductType.INAPP)
                                    .build(),
                                QueryProductDetailsParams.Product.newBuilder()
                                    .setProductId(ChispaPlayProducts.COINS_500_ID)
                                    .setProductType(BillingClient.ProductType.INAPP)
                                    .build(),
                                QueryProductDetailsParams.Product.newBuilder()
                                    .setProductId(ChispaPlayProducts.COINS_1200_ID)
                                    .setProductType(BillingClient.ProductType.INAPP)
                                    .build()
                            )
                        )
                        .build()

                    billingClient.queryProductDetailsAsync(inAppParams) { inAppResult, inAppDetails ->
                        if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            inAppDetails.forEach { detail ->
                                val offer = detail.oneTimePurchaseOfferDetails
                                if (offer != null) {
                                    collected[detail.productId] = PlayProductOffer(
                                        productId = detail.productId,
                                        formattedPrice = offer.formattedPrice
                                    )
                                }
                            }
                        }
                        onOffersLoaded(collected)
                    }
                }
            },
            onUnavailable = {
                onOffersLoaded(emptyMap())
            }
        )
    }

    fun launchPurchase(
        activity: Activity?,
        userId: String,
        itemType: String,
        itemId: String,
        amountCents: Long
    ) {
        if (activity == null) {
            onEvent(PlayBillingEvent.PlayStoreUnavailableOrUnconfigured("Se requiere una Activity activa para Google Play Billing."))
            return
        }
        val (productId, productType) = ChispaPlayProducts.playProductFor(itemType, itemId)
        pendingContextByProductId[productId] = Triple(itemType, itemId, amountCents)

        connectAndRun(
            onReady = {
                val productList = listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(productType)
                        .build()
                )
                val params = QueryProductDetailsParams.newBuilder()
                    .setProductList(productList)
                    .build()

                billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
                    if (billingResult.responseCode != BillingClient.BillingResponseCode.OK || productDetailsList.isEmpty()) {
                        onEvent(
                            PlayBillingEvent.PlayStoreUnavailableOrUnconfigured(
                                "Producto «$productId» pendiente de alta en Google Play Console (${billingResult.debugMessage.ifBlank { "código ${billingResult.responseCode}" }})."
                            )
                        )
                        return@queryProductDetailsAsync
                    }

                    val details = productDetailsList.first()
                    val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .apply {
                            if (productType == BillingClient.ProductType.SUBS) {
                                val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                                if (offerToken != null) setOfferToken(offerToken)
                            }
                        }
                        .build()

                    val flowParams = BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(listOf(productDetailsParams))
                        .setObfuscatedAccountId(userId.take(64))
                        .build()

                    val launchResult = billingClient.launchBillingFlow(activity, flowParams)
                    if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
                        onEvent(PlayBillingEvent.Error("No se pudo abrir Google Play: ${launchResult.debugMessage}"))
                    }
                }
            },
            onUnavailable = { reason ->
                onEvent(PlayBillingEvent.PlayStoreUnavailableOrUnconfigured(reason))
            }
        )
    }

    /**
     * Consumes a verified INAPP single-episode purchase token so the user can buy
     * additional episodes later using the same Play SKU (`chispa_episode_unlock`).
     * Must ONLY be called after server verification persisted the episode entitlement.
     */
    fun consumeInAppPurchase(purchaseToken: String, onCompleted: (Boolean) -> Unit = {}) {
        if (purchaseToken.isBlank()) {
            onCompleted(false)
            return
        }
        connectAndRun(
            onReady = {
                val consumeParams = com.android.billingclient.api.ConsumeParams.newBuilder()
                    .setPurchaseToken(purchaseToken)
                    .build()
                billingClient.consumeAsync(consumeParams) { result, _ ->
                    onCompleted(
                        result.responseCode == BillingClient.BillingResponseCode.OK ||
                            result.responseCode == BillingClient.BillingResponseCode.ITEM_NOT_OWNED
                    )
                }
            },
            onUnavailable = { onCompleted(false) }
        )
    }

    fun restorePurchases() {
        connectAndRun(
            onReady = {
                val subsParams = QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
                billingClient.queryPurchasesAsync(subsParams) { subsResult, subsPurchases ->
                    var foundAny = false
                    if (subsResult.responseCode == BillingClient.BillingResponseCode.OK && subsPurchases.isNotEmpty()) {
                        foundAny = true
                        handlePurchases(subsPurchases, isRestore = true)
                    }

                    val inAppParams = QueryPurchasesParams.newBuilder()
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                    billingClient.queryPurchasesAsync(inAppParams) { inAppResult, inAppPurchases ->
                        if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK && inAppPurchases.isNotEmpty()) {
                            foundAny = true
                            handlePurchases(inAppPurchases, isRestore = true)
                        }
                        if (!foundAny) {
                            onEvent(
                                PlayBillingEvent.PlayStoreUnavailableOrUnconfigured(
                                    "No se encontraron compras ni suscripciones activas en esta cuenta de Google Play."
                                )
                            )
                        }
                    }
                }
            },
            onUnavailable = { reason ->
                onEvent(PlayBillingEvent.PlayStoreUnavailableOrUnconfigured(reason))
            }
        )
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    handlePurchases(purchases, isRestore = false)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onEvent(PlayBillingEvent.Cancelled)
            }
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> {
                onEvent(
                    PlayBillingEvent.PlayStoreUnavailableOrUnconfigured(
                        "Google Play Billing no disponible (${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }})."
                    )
                )
            }
            else -> {
                onEvent(PlayBillingEvent.Error("Error de Google Play Billing: ${billingResult.debugMessage}"))
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, isRestore: Boolean) {
        purchases.forEach { purchase ->
            val productId = purchase.products.firstOrNull() ?: ChispaPlayProducts.MONTHLY_VIP_ID
            val ctx = if (isRestore) null else pendingContextByProductId.remove(productId)
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    val itemType = ctx?.first ?: when {
                        productId == ChispaPlayProducts.SINGLE_EPISODE_ID -> "episode"
                        productId.startsWith("chispa_coins_") -> "coins"
                        else -> "subscription"
                    }
                    val itemId = ctx?.second ?: when (productId) {
                        ChispaPlayProducts.ANNUAL_VIP_ID -> "annual"
                        ChispaPlayProducts.MONTHLY_VIP_ID -> "monthly"
                        ChispaPlayProducts.COINS_100_ID -> "coins_100"
                        ChispaPlayProducts.COINS_500_ID -> "coins_500"
                        ChispaPlayProducts.COINS_1200_ID -> "coins_1200"
                        else -> productId
                    }
                    val amountCents = ctx?.third ?: 0L
                    onEvent(
                        PlayPurchaseReceipt(
                            productId = productId,
                            purchaseToken = purchase.purchaseToken,
                            orderId = purchase.orderId,
                            itemType = itemType,
                            itemId = itemId,
                            amountCents = amountCents,
                            isAcknowledged = purchase.isAcknowledged
                        ).let(PlayBillingEvent::PurchaseSubmittedForVerification)
                    )
                }
                Purchase.PurchaseState.PENDING -> {
                    onEvent(PlayBillingEvent.PendingSettlement(productId))
                }
                else -> Unit
            }
        }
    }

    private fun connectAndRun(
        onReady: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (billingClient.isReady) {
            onReady()
            return
        }
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        onReady()
                    } else {
                        onUnavailable(
                            "Servicio Google Play Billing no conectado (${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }})."
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    Log.w("ChispaBilling", "Google Play Billing disconnected")
                }
            })
        } catch (e: Exception) {
            onUnavailable(e.localizedMessage ?: "Google Play Services no disponible en este entorno.")
        }
    }

    fun release() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }
}
