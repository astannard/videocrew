package com.uppergrades.videoprodpro.billing

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.entitlementDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "videoprodpro_entitlements",
)

/**
 * Pure quota & tier calculation helpers (unit-testable without Android Context).
 */
object QuotaPolicy {

    fun computeEffectiveQuota(
        tier: SubscriptionTier,
        freeTrialUsed: Int,
        studioMonthlyUsed: Int,
        studioResetAtEpochMs: Long,
        nowEpochMs: Long,
        isServerSynced: Boolean,
        serverLimitOverride: Int? = null,
    ): AiQuotaSnapshot {
        return if (tier == SubscriptionTier.STUDIO) {
            val limit = (serverLimitOverride ?: BillingCatalog.STUDIO_MONTHLY_SCRIPT_LIMIT).coerceAtLeast(1)
            val isResetDue = studioResetAtEpochMs in 1..nowEpochMs
            val effectiveUsed = if (isResetDue) 0 else studioMonthlyUsed.coerceAtLeast(0)
            val effectiveReset = if (studioResetAtEpochMs <= 0L || isResetDue) {
                nowEpochMs + BillingCatalog.MONTHLY_RESET_WINDOW_MS
            } else {
                studioResetAtEpochMs
            }
            AiQuotaSnapshot(
                tier = SubscriptionTier.STUDIO,
                used = effectiveUsed,
                limit = limit,
                resetAtEpochMs = effectiveReset,
                isServerSynced = isServerSynced,
                trialRunsUsed = freeTrialUsed.coerceAtLeast(0),
            )
        } else {
            val limit = (serverLimitOverride ?: BillingCatalog.FREE_TRIAL_SCRIPT_LIMIT).coerceAtLeast(1)
            val safeTrialUsed = freeTrialUsed.coerceAtLeast(0)
            AiQuotaSnapshot(
                tier = tier,
                used = safeTrialUsed,
                limit = limit,
                resetAtEpochMs = null,
                isServerSynced = isServerSynced,
                trialRunsUsed = safeTrialUsed,
            )
        }
    }

    /**
     * Resolves highest active tier from a set of acknowledged Play product IDs.
     */
    fun resolveHighestTier(activeProductIds: Collection<String>): SubscriptionTier {
        if (activeProductIds.any {
                it == BillingCatalog.PRODUCT_STUDIO_MONTHLY ||
                    it == BillingCatalog.PRODUCT_STUDIO_ANNUAL
            }
        ) {
            return SubscriptionTier.STUDIO
        }
        if (activeProductIds.any { it == BillingCatalog.PRODUCT_PRO_UNLOCK }) {
            return SubscriptionTier.PRO
        }
        return SubscriptionTier.FREE
    }
}

/**
 * Persists user subscription tier, Play purchase metadata, and managed AI script quota.
 *
 * Local counters keep UI instant offline; whenever the Managed AI backend responds,
 * [syncServerQuota] updates local state with the server-authoritative values.
 */
class EntitlementRepository(
    private val context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val deviceHashProvider: DeviceHashProvider = AndroidDeviceHashProvider(context),
) {

    private object Keys {
        val TIER = stringPreferencesKey("subscription_tier")
        val ACTIVE_PRODUCT_ID = stringPreferencesKey("active_product_id")
        val ACTIVE_PURCHASE_TOKEN = stringPreferencesKey("active_purchase_token")
        val FREE_TRIAL_USED = intPreferencesKey("free_trial_used")
        val STUDIO_MONTHLY_USED = intPreferencesKey("studio_monthly_used")
        val STUDIO_MONTHLY_LIMIT = intPreferencesKey("studio_monthly_limit")
        val STUDIO_RESET_AT_MS = longPreferencesKey("studio_reset_at_ms")
        val IS_SERVER_SYNCED = booleanPreferencesKey("is_server_synced")
        val INSTALL_ID = stringPreferencesKey("install_id")
        val LAST_SYNCED_MS = longPreferencesKey("last_synced_ms")
        val REVIEW_ACCESS_UNTIL_MS = longPreferencesKey("review_access_until_ms")
    }

    /**
     * The tier in force now. Review access sits on top of the stored tier, so a Google Play
     * check that finds no purchases can't switch it off.
     */
    private fun effectiveTier(prefs: Preferences, now: Long): SubscriptionTier {
        if ((prefs[Keys.REVIEW_ACCESS_UNTIL_MS] ?: 0L) > now) return SubscriptionTier.STUDIO
        return prefs[Keys.TIER]
            ?.let { raw -> runCatching { SubscriptionTier.valueOf(raw) }.getOrNull() }
            ?: SubscriptionTier.FREE
    }

    val entitlement: Flow<UserEntitlement> = context.entitlementDataStore.data.map { prefs ->
        val now = clock()
        val tier = effectiveTier(prefs, now)
        val serverLimit = prefs[Keys.STUDIO_MONTHLY_LIMIT]?.takeIf { it > 0 }
        val quota = QuotaPolicy.computeEffectiveQuota(
            tier = tier,
            freeTrialUsed = prefs[Keys.FREE_TRIAL_USED] ?: 0,
            studioMonthlyUsed = prefs[Keys.STUDIO_MONTHLY_USED] ?: 0,
            studioResetAtEpochMs = prefs[Keys.STUDIO_RESET_AT_MS] ?: 0L,
            nowEpochMs = now,
            isServerSynced = prefs[Keys.IS_SERVER_SYNCED] ?: false,
            serverLimitOverride = if (tier == SubscriptionTier.STUDIO) serverLimit else null,
        )
        val installId = prefs[Keys.INSTALL_ID].orEmpty()
        UserEntitlement(
            tier = tier,
            activeProductId = prefs[Keys.ACTIVE_PRODUCT_ID]?.takeIf { it.isNotBlank() },
            activePurchaseToken = prefs[Keys.ACTIVE_PURCHASE_TOKEN]?.takeIf { it.isNotBlank() },
            quota = quota,
            installId = installId,
            deviceHash = deviceHashProvider.getDeviceHash(installId),
            lastSyncedEpochMs = prefs[Keys.LAST_SYNCED_MS] ?: 0L,
        )
    }

    suspend fun getEntitlement(): UserEntitlement {
        ensureInstallId()
        return entitlement.first()
    }

    suspend fun ensureInstallId(): String {
        var resolved = ""
        context.entitlementDataStore.edit { prefs ->
            val existing = prefs[Keys.INSTALL_ID]
            if (existing.isNullOrBlank()) {
                resolved = UUID.randomUUID().toString()
                prefs[Keys.INSTALL_ID] = resolved
            } else {
                resolved = existing
            }
        }
        return resolved
    }

    suspend fun updateFromPlayPurchases(
        activeProductIds: List<String>,
        primaryProductId: String?,
        primaryPurchaseToken: String?,
    ) {
        val now = clock()
        val resolvedTier = QuotaPolicy.resolveHighestTier(activeProductIds)
        context.entitlementDataStore.edit { prefs ->
            val previousTier = prefs[Keys.TIER]
                ?.let { runCatching { SubscriptionTier.valueOf(it) }.getOrNull() }
                ?: SubscriptionTier.FREE

            prefs[Keys.TIER] = resolvedTier.name
            if (!primaryProductId.isNullOrBlank()) {
                prefs[Keys.ACTIVE_PRODUCT_ID] = primaryProductId
            } else {
                prefs.remove(Keys.ACTIVE_PRODUCT_ID)
            }
            if (!primaryPurchaseToken.isNullOrBlank()) {
                prefs[Keys.ACTIVE_PURCHASE_TOKEN] = primaryPurchaseToken
            } else {
                prefs.remove(Keys.ACTIVE_PURCHASE_TOKEN)
            }
            // Start a fresh monthly window when newly upgrading to Pro.
            if (resolvedTier == SubscriptionTier.STUDIO && previousTier != SubscriptionTier.STUDIO) {
                prefs[Keys.STUDIO_MONTHLY_USED] = 0
                prefs[Keys.STUDIO_RESET_AT_MS] = now + BillingCatalog.MONTHLY_RESET_WINDOW_MS
            }
            prefs[Keys.LAST_SYNCED_MS] = now
        }
    }

    /** Opens Pro until [untilEpochMs] after the server accepted a review code. */
    suspend fun grantReviewAccess(untilEpochMs: Long) {
        context.entitlementDataStore.edit { prefs ->
            prefs[Keys.REVIEW_ACCESS_UNTIL_MS] = untilEpochMs
        }
    }

    suspend fun syncServerQuota(serverQuota: AiQuotaSnapshot) {
        val now = clock()
        context.entitlementDataStore.edit { prefs ->
            prefs[Keys.TIER] = serverQuota.tier.name
            if (serverQuota.tier == SubscriptionTier.STUDIO) {
                prefs[Keys.STUDIO_MONTHLY_USED] = serverQuota.used.coerceAtLeast(0)
                if (serverQuota.limit > 0) {
                    prefs[Keys.STUDIO_MONTHLY_LIMIT] = serverQuota.limit
                }
                if (serverQuota.resetAtEpochMs != null && serverQuota.resetAtEpochMs > 0L) {
                    prefs[Keys.STUDIO_RESET_AT_MS] = serverQuota.resetAtEpochMs
                }
                if (serverQuota.trialRunsUsed > 0) {
                    prefs[Keys.FREE_TRIAL_USED] = serverQuota.trialRunsUsed.coerceAtLeast(0)
                }
            } else {
                prefs[Keys.FREE_TRIAL_USED] = serverQuota.effectiveTrialRunsUsed.coerceAtLeast(0)
            }
            prefs[Keys.IS_SERVER_SYNCED] = true
            prefs[Keys.LAST_SYNCED_MS] = now
        }
    }

    suspend fun recordLocalManagedGeneration() {
        val now = clock()
        context.entitlementDataStore.edit { prefs ->
            val tier = effectiveTier(prefs, now)
            if (tier == SubscriptionTier.STUDIO) {
                val resetAt = prefs[Keys.STUDIO_RESET_AT_MS] ?: 0L
                val isResetDue = resetAt in 1..now
                val current = if (isResetDue) 0 else (prefs[Keys.STUDIO_MONTHLY_USED] ?: 0)
                prefs[Keys.STUDIO_MONTHLY_USED] = current + 1
                if (resetAt <= 0L || isResetDue) {
                    prefs[Keys.STUDIO_RESET_AT_MS] = now + BillingCatalog.MONTHLY_RESET_WINDOW_MS
                }
            } else {
                val current = prefs[Keys.FREE_TRIAL_USED] ?: 0
                prefs[Keys.FREE_TRIAL_USED] = current + 1
            }
        }
    }
}
