package com.uppergrades.videoprodpro.billing

import com.android.billingclient.api.ProductDetails
import kotlinx.serialization.Serializable

@Serializable
enum class SubscriptionTier(val displayName: String) {
    FREE("Free"),
    PRO("Pro"),
    STUDIO("Pro"),
}

object BillingCatalog {
    const val PRODUCT_STUDIO_MONTHLY = "videocrew_pro_monthly"
    const val PRODUCT_STUDIO_ANNUAL = "videocrew_pro_annual"
    const val PRODUCT_PRO_UNLOCK = "videocrew_pro_unlock"

    val SUBSCRIPTION_PRODUCT_IDS = listOf(
        PRODUCT_STUDIO_MONTHLY,
        PRODUCT_STUDIO_ANNUAL,
    )

    /**
     * One-time products offered on the paywall. The one-time Pro unlock is switched off for
     * launch (subscriptions only). To bring it back, uncomment PRODUCT_PRO_UNLOCK below and make
     * the product active in Play Console. Purchases of it are still recognised everywhere
     * (tierForProductId, EntitlementRepository, the backend), so anyone who already owns it keeps Pro.
     */
    val ONE_TIME_PRODUCT_IDS: List<String> = listOf(
        // PRODUCT_PRO_UNLOCK,
    )

    const val FREE_TRIAL_SCRIPT_LIMIT = 5
    const val STUDIO_MONTHLY_SCRIPT_LIMIT = 200
    const val FREE_SHOT_EDITS_PER_SCENE = 10
    const val PAID_SHOT_EDITS_PER_CREDIT = 5
    const val MONTHLY_RESET_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L

    fun tierForProductId(productId: String?): SubscriptionTier = when (productId) {
        PRODUCT_STUDIO_MONTHLY, PRODUCT_STUDIO_ANNUAL -> SubscriptionTier.STUDIO
        PRODUCT_PRO_UNLOCK -> SubscriptionTier.PRO
        else -> SubscriptionTier.FREE
    }

    /**
     * Fallback preview offers shown before Play Console SKUs are published or when offline.
     * Purchasing requires live Play Store [ProductDetails].
     */
    fun previewOffers(): List<PlanOffer> = listOf(
        PlanOffer(
            productId = PRODUCT_STUDIO_ANNUAL,
            title = "Pro Annual",
            billingPeriodLabel = "per year",
            formattedPrice = "$49.99",
            badge = "Best Value",
            trialDescription = "7-day free trial",
            isSubscription = true,
            isRecommended = true,
            isLiveStoreOffer = false,
        ),
        PlanOffer(
            productId = PRODUCT_STUDIO_MONTHLY,
            title = "Pro Monthly",
            billingPeriodLabel = "per month",
            formattedPrice = "$5.99",
            badge = null,
            trialDescription = "7-day free trial",
            isSubscription = true,
            isRecommended = false,
            isLiveStoreOffer = false,
        ),
    )
}

data class PlanOffer(
    val productId: String,
    val title: String,
    val billingPeriodLabel: String,
    val formattedPrice: String,
    val badge: String? = null,
    val trialDescription: String? = null,
    val isSubscription: Boolean = true,
    val isRecommended: Boolean = false,
    val isLiveStoreOffer: Boolean = false,
    val offerToken: String? = null,
    val productDetails: ProductDetails? = null,
)

@Serializable
data class AiQuotaSnapshot(
    val tier: SubscriptionTier = SubscriptionTier.FREE,
    val used: Int = 0,
    val limit: Int = BillingCatalog.FREE_TRIAL_SCRIPT_LIMIT,
    val resetAtEpochMs: Long? = null,
    val isServerSynced: Boolean = false,
    val trialRunsUsed: Int = 0,
    val consumedTrialRun: Boolean = false,
    val trialRunNumber: Int? = null,
) {
    val effectiveTrialRunsUsed: Int
        get() = if (tier == SubscriptionTier.STUDIO) {
            trialRunsUsed.coerceAtLeast(0)
        } else {
            maxOf(used, trialRunsUsed).coerceAtLeast(0)
        }

    val remaining: Int
        get() = (limit - used).coerceAtLeast(0)

    val isExhausted: Boolean
        get() = limit > 0 && remaining <= 0

    fun badgeSummary(): String = when (tier) {
        SubscriptionTier.STUDIO -> "Pro · $remaining/$limit AI scripts left"
        SubscriptionTier.PRO -> if (remaining > 0) {
            ProTrialPolicy.formatRemainingRunsChip(remaining, limit)
        } else {
            "0 of $limit Pro scripts left · Upgrade for Cloud AI"
        }
        SubscriptionTier.FREE -> ProTrialPolicy.formatRemainingRunsChip(remaining, limit)
    }
}

@Serializable
data class ShotEditAllowance(
    val sceneKey: String = "",
    val used: Int = 0,
    val freeLimit: Int = BillingCatalog.FREE_SHOT_EDITS_PER_SCENE,
    val freeRemaining: Int = BillingCatalog.FREE_SHOT_EDITS_PER_SCENE,
    val paidBundleSize: Int = BillingCatalog.PAID_SHOT_EDITS_PER_CREDIT,
    val paidBundleRemaining: Int = 0,
    val chargedCreditThisRequest: Boolean = false,
) {
    fun formatHelperText(): String = when {
        freeRemaining > 0 -> "$freeRemaining/$freeLimit free shot edits left for this scene"
        paidBundleRemaining > 0 -> "$paidBundleRemaining/$paidBundleSize shot edits left in this credit pack"
        else -> "Next shot edit uses 1 credit (includes $paidBundleSize shot edits)"
    }
}

@Serializable
data class UserEntitlement(
    val tier: SubscriptionTier = SubscriptionTier.FREE,
    val activeProductId: String? = null,
    val activePurchaseToken: String? = null,
    val quota: AiQuotaSnapshot = AiQuotaSnapshot(),
    val installId: String = "",
    val deviceHash: String = "",
    val lastSyncedEpochMs: Long = 0L,
) {
    val hasPaidPro: Boolean
        get() = tier == SubscriptionTier.PRO || tier == SubscriptionTier.STUDIO

    val hasActiveProTrial: Boolean
        get() = !hasPaidPro && !quota.isExhausted

    val hasProFeatures: Boolean
        get() = hasPaidPro || hasActiveProTrial

    val hasStudioSubscription: Boolean
        get() = tier == SubscriptionTier.STUDIO

    val canUseManagedCloudAi: Boolean
        get() = !quota.isExhausted
}

data class BillingUiState(
    val isConnected: Boolean = false,
    val isLoadingProducts: Boolean = false,
    val isPurchasing: Boolean = false,
    val billingUnavailable: Boolean = false,
    val offers: List<PlanOffer> = BillingCatalog.previewOffers(),
    val entitlement: UserEntitlement = UserEntitlement(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)
