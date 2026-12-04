package com.uppergrades.videoprodpro.billing

import com.android.billingclient.api.ProductDetails
import kotlinx.serialization.Serializable

@Serializable
enum class SubscriptionTier(val displayName: String) {
    FREE("Free"),
    PRO("Pro"),
    STUDIO("Studio"),
}

object BillingCatalog {
    const val PRODUCT_STUDIO_MONTHLY = "videoprodpro_studio_monthly"
    const val PRODUCT_STUDIO_ANNUAL = "videoprodpro_studio_annual"
    const val PRODUCT_PRO_UNLOCK = "videoprodpro_pro_unlock"

    val SUBSCRIPTION_PRODUCT_IDS = listOf(
        PRODUCT_STUDIO_MONTHLY,
        PRODUCT_STUDIO_ANNUAL,
    )

    val ONE_TIME_PRODUCT_IDS = listOf(
        PRODUCT_PRO_UNLOCK,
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
            title = "Studio Annual",
            billingPeriodLabel = "per year",
            formattedPrice = "$49.99/yr",
            badge = "Best Value · Save 30%",
            trialDescription = "7-day free trial",
            isSubscription = true,
            isRecommended = true,
            isLiveStoreOffer = false,
        ),
        PlanOffer(
            productId = PRODUCT_STUDIO_MONTHLY,
            title = "Studio Monthly",
            billingPeriodLabel = "per month",
            formattedPrice = "$5.99/mo",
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
) {
    val remaining: Int
        get() = (limit - used).coerceAtLeast(0)

    val isExhausted: Boolean
        get() = limit > 0 && remaining <= 0

    fun badgeSummary(): String = when (tier) {
        SubscriptionTier.STUDIO -> "Studio · $remaining/$limit AI scripts left"
        SubscriptionTier.PRO -> if (remaining > 0) {
            "Pro · $remaining/$limit trial AI scripts"
        } else {
            "Pro · Upgrade to Studio for Cloud AI"
        }
        SubscriptionTier.FREE -> if (remaining > 0) {
            "Free Trial · $remaining/$limit AI scripts left"
        } else {
            "Free Trial Used · Upgrade to Studio"
        }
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
    val lastSyncedEpochMs: Long = 0L,
) {
    val hasProFeatures: Boolean
        get() = tier == SubscriptionTier.PRO || tier == SubscriptionTier.STUDIO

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
