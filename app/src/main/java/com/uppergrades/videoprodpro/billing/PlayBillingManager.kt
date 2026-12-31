package com.uppergrades.videoprodpro.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.UnfetchedProduct
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryPurchasesAsync
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Google Play Billing Library 9.x manager for VideoProdPro subscriptions & one-time unlocks.
 *
 * Uses [BillingClient.Builder.enableAutoServiceReconnection], [PendingPurchasesParams],
 * [ProductDetails] + subscription offer tokens, mandatory purchase acknowledgment, and
 * PBL 9 sub-response code handling.
 */
class PlayBillingManager(
    context: Context,
    private val entitlementRepository: EntitlementRepository,
    private val analytics: com.uppergrades.videoprodpro.analytics.ProTrialAnalytics =
        com.uppergrades.videoprodpro.analytics.NoOpProTrialAnalytics,
    private val serverVerifier: PurchaseServerVerifier? = null,
) : PurchasesUpdatedListener {

    /** Tokens the server has verified this session, so restores don't re-send them. */
    private val serverVerifiedTokens = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    private var lastPaywallSource: com.uppergrades.videoprodpro.analytics.PaywallSource? = null

    fun setLastPaywallSource(source: com.uppergrades.videoprodpro.analytics.PaywallSource?) {
        lastPaywallSource = source
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    private var billingClient: BillingClient? = null

    /** Why Google Play last returned no plans, in words a customer can read. Null once plans load. */
    private var catalogProblem: String? = null

    init {
        scope.launch {
            entitlementRepository.entitlement.collect { ent ->
                _uiState.update { it.copy(entitlement = ent) }
            }
        }
    }

    fun start() {
        if (billingClient != null) {
            refreshCatalogAndPurchases()
            return
        }
        val client = BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build(),
            )
            .enableAutoServiceReconnection()
            .build()
        billingClient = client

        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    when (billingResult.responseCode) {
                        BillingClient.BillingResponseCode.OK -> {
                            _uiState.update {
                                it.copy(
                                    isConnected = true,
                                    billingUnavailable = false,
                                    errorMessage = null,
                                )
                            }
                            refreshCatalogAndPurchases()
                        }

                        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> {
                            Log.w(TAG, "Play Billing unavailable: ${billingResult.debugMessage}")
                            _uiState.update {
                                it.copy(
                                    isConnected = false,
                                    billingUnavailable = true,
                                    isLoadingProducts = false,
                                )
                            }
                        }

                        else -> {
                            Log.w(
                                TAG,
                                "Play Billing setup code=${billingResult.responseCode}: ${billingResult.debugMessage}",
                            )
                            _uiState.update {
                                it.copy(
                                    isConnected = false,
                                    isLoadingProducts = false,
                                )
                            }
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    // Auto-reconnection is enabled on BillingClient; mark disconnected until next call.
                    _uiState.update { it.copy(isConnected = false) }
                }
            },
        )
    }

    fun refreshCatalogAndPurchases() {
        val client = billingClient ?: return
        scope.launch {
            loadOffers(client)
            queryAndSyncActivePurchases(client, showRestoreMessage = false)
        }
    }

    /**
     * Asks Google Play for the plans again if they haven't loaded yet. Called whenever the
     * subscribe screen opens, so one failed attempt at start-up doesn't last until the app is
     * fully closed.
     */
    fun reloadCatalogIfMissing() {
        val state = _uiState.value
        if (state.isLoadingProducts || state.offers.any { it.isSubscription && it.isLiveStoreOffer }) return
        start()
    }

    private suspend fun loadOffers(client: BillingClient): List<PlanOffer> {
        _uiState.update { it.copy(isLoadingProducts = true) }
        val liveOffers = queryAllProductOffers(client)
        _uiState.update { state ->
            state.copy(
                isLoadingProducts = false,
                billingUnavailable = if (liveOffers.isNotEmpty()) false else state.billingUnavailable,
                // Never swap plans that already loaded for the fallback ones.
                offers = liveOffers.ifEmpty {
                    state.offers.filter { it.isLiveStoreOffer }
                        .ifEmpty { BillingCatalog.previewOffers() }
                },
            )
        }
        return liveOffers
    }

    fun restorePurchases() {
        val client = billingClient
        if (client == null) {
            start()
            return
        }
        scope.launch {
            _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
            queryAndSyncActivePurchases(client, showRestoreMessage = true)
        }
    }

    fun launchPurchase(activity: Activity, offer: PlanOffer) {
        val client = billingClient
        if (client == null) {
            start()
            _uiState.update {
                it.copy(errorMessage = "Still connecting to Google Play. Please try again in a moment.")
            }
            return
        }
        val details = offer.productDetails
        if (details == null || !offer.isLiveStoreOffer) {
            // The plans haven't loaded, so the price on screen is only a placeholder. Try once
            // more, then let the customer see the real price before they tap again.
            _uiState.update { it.copy(isPurchasing = true, errorMessage = null, statusMessage = null) }
            scope.launch {
                val loaded = loadOffers(client).any { it.productId == offer.productId }
                _uiState.update {
                    it.copy(
                        isPurchasing = false,
                        statusMessage = if (loaded) "Plans loaded. Check the price, then tap again." else null,
                        errorMessage = if (loaded) {
                            null
                        } else {
                            catalogProblem ?: "Google Play didn't return this plan. Please try again later."
                        },
                    )
                }
            }
            return
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (offer.isSubscription) {
            val token = offer.offerToken
            if (token.isNullOrBlank()) {
                _uiState.update {
                    it.copy(errorMessage = "No eligible subscription offer found for ${offer.title}.")
                }
                return
            }
            productParamsBuilder.setOfferToken(token)
        }

        _uiState.update { it.copy(isPurchasing = true, errorMessage = null, statusMessage = null) }
        scope.launch {
            // Tag the purchase with this app account so Google's notifications can be
            // matched to the user even if the app never reports the purchase itself.
            val accountId = serverVerifier?.accountId()?.takeIf { it.isNotBlank() && it.length <= 64 }
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
                .apply { accountId?.let { setObfuscatedAccountId(it) } }
                .build()
            val result = client.launchBillingFlow(activity, flowParams)
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _uiState.update {
                    it.copy(
                        isPurchasing = false,
                        errorMessage = formatBillingError(result),
                    )
                }
            }
        }
    }

    fun clearTransientMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        scope.launch {
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    val list = purchases.orEmpty()
                    if (list.isNotEmpty()) {
                        processPurchases(list, showActivatedBanner = true)
                    } else {
                        _uiState.update { it.copy(isPurchasing = false) }
                    }
                }

                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    _uiState.update {
                        it.copy(
                            isPurchasing = false,
                            statusMessage = "Purchase canceled.",
                        )
                    }
                }

                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    _uiState.update { it.copy(isPurchasing = false) }
                    billingClient?.let { queryAndSyncActivePurchases(it, showRestoreMessage = true) }
                }

                else -> {
                    _uiState.update {
                        it.copy(
                            isPurchasing = false,
                            errorMessage = formatBillingError(billingResult),
                        )
                    }
                }
            }
        }
    }

    private suspend fun queryAllProductOffers(client: BillingClient): List<PlanOffer> {
        val resultOffers = mutableListOf<PlanOffer>()

        val subsProducts = BillingCatalog.SUBSCRIPTION_PRODUCT_IDS.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(subsProducts)
            .build()
        val subsReply = fetchProducts(client, subsParams)
        catalogProblem = describeCatalogProblem(subsReply)
        if (subsReply?.first?.responseCode == BillingClient.BillingResponseCode.OK) {
            val detailsList = subsReply.second.productDetailsList
            // Present Annual first (recommended), then Monthly.
            val ordered = listOf(
                BillingCatalog.PRODUCT_STUDIO_ANNUAL,
                BillingCatalog.PRODUCT_STUDIO_MONTHLY,
            ).mapNotNull { id -> detailsList.firstOrNull { it.productId == id } }

            ordered.forEach { details ->
                toSubscriptionPlanOffer(details)?.let { resultOffers.add(it) }
            }
        }

        // Skipped while no one-time products are offered: Play rejects an empty product list.
        if (BillingCatalog.ONE_TIME_PRODUCT_IDS.isNotEmpty()) {
            val inAppProducts = BillingCatalog.ONE_TIME_PRODUCT_IDS.map { productId ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(productId)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
            val inAppParams = QueryProductDetailsParams.newBuilder()
                .setProductList(inAppProducts)
                .build()
            val inAppReply = fetchProducts(client, inAppParams)
            if (inAppReply?.first?.responseCode == BillingClient.BillingResponseCode.OK) {
                inAppReply.second.productDetailsList.forEach { details ->
                    toOneTimePlanOffer(details)?.let { resultOffers.add(it) }
                }
            }
        }

        return resultOffers
    }

    /** Null means Google Play never answered. */
    private suspend fun fetchProducts(
        client: BillingClient,
        params: QueryProductDetailsParams,
    ): Pair<BillingResult, QueryProductDetailsResult>? = withTimeoutOrNull(CATALOG_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            client.queryProductDetailsAsync(params) { billingResult, detailsResult ->
                if (continuation.isActive) continuation.resume(billingResult to detailsResult)
            }
        }
    }

    /** The codes in brackets are for support: they say exactly what Google Play replied. */
    private fun describeCatalogProblem(
        reply: Pair<BillingResult, QueryProductDetailsResult>?,
    ): String? {
        if (reply == null) {
            Log.w(TAG, "Plans: no reply from Google Play")
            return "Google Play didn't answer. Check your connection and try again. (Play T)"
        }
        val (result, details) = reply
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "Plans: code=${result.responseCode} ${result.debugMessage}")
            return "Google Play couldn't load the plans. Check you're signed in to the Play Store and online, " +
                "then try again. (Play R${result.responseCode})"
        }
        val missing = details.unfetchedProductList
        missing.forEach { Log.w(TAG, "Plans: ${it.productId} not returned, status=${it.statusCode}") }
        if (details.productDetailsList.isNotEmpty()) return null
        val status = missing.firstOrNull()?.statusCode
        return when (status) {
            UnfetchedProduct.StatusCode.PRODUCT_NOT_FOUND ->
                "Google Play can't find VideoCrew's plans for this account yet. Please try again later. (Play P$status)"
            UnfetchedProduct.StatusCode.NO_ELIGIBLE_OFFER ->
                "Google Play has no VideoCrew plan available for this account or country. (Play P$status)"
            else -> "Google Play returned no plans. Please try again later. (Play P${status ?: "none"})"
        }
    }

    private fun toSubscriptionPlanOffer(details: ProductDetails): PlanOffer? {
        val offers = details.subscriptionOfferDetails.orEmpty()
        if (offers.isEmpty()) return null

        // Prefer an offer containing a free trial phase (priceAmountMicros == 0L) if eligible.
        val selectedOffer = offers.firstOrNull { offer ->
            offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
        } ?: offers.first()

        val phases = selectedOffer.pricingPhases.pricingPhaseList
        val recurringPhase = phases.lastOrNull() ?: return null
        val trialPhase = phases.firstOrNull { it.priceAmountMicros == 0L }
        val isAnnual = details.productId == BillingCatalog.PRODUCT_STUDIO_ANNUAL

        return PlanOffer(
            productId = details.productId,
            title = if (isAnnual) "Pro Annual" else "Pro Monthly",
            billingPeriodLabel = if (isAnnual) "per year" else "per month",
            formattedPrice = recurringPhase.formattedPrice,
            badge = if (isAnnual) "Best Value" else null,
            trialDescription = trialPhase?.let { formatTrialPeriod(it.billingPeriod) },
            isSubscription = true,
            isRecommended = isAnnual,
            isLiveStoreOffer = true,
            offerToken = selectedOffer.offerToken,
            productDetails = details,
        )
    }

    private fun toOneTimePlanOffer(details: ProductDetails): PlanOffer? {
        val oneTime = details.oneTimePurchaseOfferDetails ?: return null
        return PlanOffer(
            productId = details.productId,
            title = "Pro On-Device Unlock",
            billingPeriodLabel = "one-time",
            formattedPrice = oneTime.formattedPrice,
            badge = "No Subscription",
            trialDescription = null,
            isSubscription = false,
            isRecommended = false,
            isLiveStoreOffer = true,
            offerToken = null,
            productDetails = details,
        )
    }

    /** Checks an app-store review code with the server and opens Pro if it's right. */
    suspend fun redeemReviewCode(code: String): ReviewCodeResult {
        val result = serverVerifier?.redeemReviewCode(code.trim()) ?: ReviewCodeResult.Unavailable
        if (result is ReviewCodeResult.Granted) {
            entitlementRepository.grantReviewAccess(result.untilEpochMs)
        }
        return result
    }

    private suspend fun queryAndSyncActivePurchases(
        client: BillingClient,
        showRestoreMessage: Boolean,
    ) {
        val subsPurchases = runCatching {
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build(),
            ).purchasesList
        }.getOrDefault(emptyList())

        val inAppPurchases = runCatching {
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build(),
            ).purchasesList
        }.getOrDefault(emptyList())

        val combined = subsPurchases + inAppPurchases
        processPurchases(combined, showActivatedBanner = false)

        if (showRestoreMessage) {
            val activeTier = entitlementRepository.getEntitlement().tier
            _uiState.update {
                it.copy(
                    statusMessage = if (activeTier != SubscriptionTier.FREE) {
                        "Restored ${activeTier.displayName} plan."
                    } else {
                        "No active Google Play subscriptions found for this account."
                    },
                )
            }
        }
    }

    private suspend fun processPurchases(
        purchases: List<Purchase>,
        showActivatedBanner: Boolean,
    ) {
        val client = billingClient
        val activePurchased = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        val hasPending = purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }

        // Acknowledge any newly completed purchases (mandatory within 3 days on Google Play).
        for (purchase in activePurchased) {
            if (!purchase.isAcknowledged && client != null) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                val ackResult = runCatching { client.acknowledgePurchase(ackParams) }.getOrNull()
                if (ackResult?.responseCode != BillingClient.BillingResponseCode.OK) {
                    Log.w(TAG, "Failed to acknowledge purchase: ${ackResult?.debugMessage}")
                }
            }
        }

        // Report each purchase to the backend so it can verify it with Google and keep the
        // AI-script entitlement in sync (renewals, refunds, upgrades arrive via RTDN).
        serverVerifier?.let { verifier ->
            activePurchased
                .filter { it.purchaseToken !in serverVerifiedTokens }
                .forEach { purchase ->
                    scope.launch {
                        val ok = verifier.verify(purchase.purchaseToken, purchase.products.firstOrNull())
                        if (ok) serverVerifiedTokens += purchase.purchaseToken
                    }
                }
        }

        val allProductIds = activePurchased.flatMap { it.products }
        val studioPurchase = activePurchased.firstOrNull { p ->
            p.products.any {
                it == BillingCatalog.PRODUCT_STUDIO_ANNUAL ||
                    it == BillingCatalog.PRODUCT_STUDIO_MONTHLY
            }
        }
        val primaryPurchase = studioPurchase ?: activePurchased.firstOrNull()
        val primaryProductId = primaryPurchase?.products?.firstOrNull()

        entitlementRepository.updateFromPlayPurchases(
            activeProductIds = allProductIds,
            primaryProductId = primaryProductId,
            primaryPurchaseToken = primaryPurchase?.purchaseToken,
        )

        if (showActivatedBanner && activePurchased.isNotEmpty() && primaryProductId != null) {
            val resolvedTier = QuotaPolicy.resolveHighestTier(allProductIds)
            analytics.logUpgradeCompleted(
                productId = primaryProductId,
                tier = resolvedTier.displayName,
                source = lastPaywallSource,
            )
        }

        val message = when {
            showActivatedBanner && studioPurchase != null ->
                "Welcome to VideoCrew Pro. 200 Cloud AI scripts/month unlocked."
            showActivatedBanner && activePurchased.isNotEmpty() ->
                "Purchase activated. Thank you for supporting VideoCrew."
            hasPending ->
                "Your purchase is pending confirmation from Google Play."
            else -> null
        }

        _uiState.update {
            it.copy(
                isPurchasing = false,
                statusMessage = message ?: it.statusMessage,
            )
        }
    }

    private fun formatBillingError(result: BillingResult): String {
        return when (result.responseCode) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
                "Google Play Billing is unavailable on this device."
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
            -> "Can't reach Google Play right now. Check your internet connection and try again."
            BillingClient.BillingResponseCode.DEVELOPER_ERROR ->
                "Subscription catalog is not configured in Play Console yet."
            else -> {
                val debug = result.debugMessage.takeIf { it.isNotBlank() }
                if (debug != null) "Purchase could not be completed: $debug"
                else "Purchase could not be completed (code ${result.responseCode})."
            }
        }
    }

    private fun formatTrialPeriod(isoPeriod: String): String = when (isoPeriod.uppercase()) {
        "P3D" -> "3-day free trial"
        "P7D", "P1W" -> "7-day free trial"
        "P14D", "P2W" -> "14-day free trial"
        "P1M" -> "1-month free trial"
        else -> "Free trial included"
    }

    fun close() {
        billingClient?.endConnection()
        billingClient = null
    }

    companion object {
        private const val TAG = "PlayBillingManager"
        private const val CATALOG_TIMEOUT_MS = 15_000L
    }
}
