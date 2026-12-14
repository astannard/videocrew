package com.uppergrades.videoprodpro.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics

enum class PaywallSource(val analyticsValue: String) {
    RUN_3("run3"),
    RUN_5("run5"),
    LOCKED_BUTTON("locked_button"),
    SETTINGS("settings"),
    STUDIO_BAR("studio_bar"),
    ASSEMBLY_EXPORT("assembly_export"),
    EXPORT_MILESTONE("export_milestone"),
}

interface ProTrialAnalytics {
    fun logTrialRunUsed(
        runNumber: Int,
        remaining: Int,
        action: String,
    )

    fun logTrialTimeSavedShown(
        runNumber: Int,
        elapsedSeconds: Int,
        estimatedManualMinutes: Int,
        shotCount: Int,
    )

    fun logPaywallShown(source: PaywallSource)

    fun logUpgradeStarted(
        productId: String,
        source: PaywallSource?,
    )

    fun logUpgradeCompleted(
        productId: String,
        tier: String,
        source: PaywallSource?,
    )

    companion object {
        const val EVENT_TRIAL_RUN_USED = "trial_run_used"
        const val EVENT_TRIAL_TIME_SAVED_SHOWN = "trial_time_saved_shown"
        const val EVENT_PAYWALL_SHOWN = "paywall_shown"
        const val EVENT_UPGRADE_STARTED = "upgrade_started"
        const val EVENT_UPGRADE_COMPLETED = "upgrade_completed"
    }
}

object NoOpProTrialAnalytics : ProTrialAnalytics {
    override fun logTrialRunUsed(runNumber: Int, remaining: Int, action: String) = Unit
    override fun logTrialTimeSavedShown(
        runNumber: Int,
        elapsedSeconds: Int,
        estimatedManualMinutes: Int,
        shotCount: Int,
    ) = Unit
    override fun logPaywallShown(source: PaywallSource) = Unit
    override fun logUpgradeStarted(productId: String, source: PaywallSource?) = Unit
    override fun logUpgradeCompleted(productId: String, tier: String, source: PaywallSource?) = Unit
}

/**
 * Logs Pro trial funnel events to Firebase Analytics when Firebase is configured,
 * falling back cleanly to structured logcat output in local/unconfigured builds.
 */
class FirebaseProTrialAnalytics(
    context: Context,
) : ProTrialAnalytics {

    private val appContext = context.applicationContext

    private fun logEvent(name: String, params: Map<String, Any>) {
        Log.i(TAG, "$name $params")
        val hasFirebase = runCatching {
            FirebaseApp.getApps(appContext).isNotEmpty()
        }.getOrDefault(false)
        if (!hasFirebase) return

        runCatching {
            val bundle = Bundle().apply {
                params.forEach { (key, value) ->
                    when (value) {
                        is Int -> putLong(key, value.toLong())
                        is Long -> putLong(key, value)
                        is Double -> putDouble(key, value)
                        is Float -> putDouble(key, value.toDouble())
                        else -> putString(key, value.toString())
                    }
                }
            }
            FirebaseAnalytics.getInstance(appContext).logEvent(name, bundle)
        }.onFailure { err ->
            Log.w(TAG, "Firebase Analytics log failed for $name: ${err.localizedMessage}")
        }
    }

    override fun logTrialRunUsed(runNumber: Int, remaining: Int, action: String) {
        logEvent(
            ProTrialAnalytics.EVENT_TRIAL_RUN_USED,
            mapOf(
                "run_number" to runNumber,
                "remaining" to remaining,
                "action" to action,
            ),
        )
    }

    override fun logTrialTimeSavedShown(
        runNumber: Int,
        elapsedSeconds: Int,
        estimatedManualMinutes: Int,
        shotCount: Int,
    ) {
        logEvent(
            ProTrialAnalytics.EVENT_TRIAL_TIME_SAVED_SHOWN,
            mapOf(
                "run_number" to runNumber,
                "elapsed_seconds" to elapsedSeconds,
                "estimated_manual_minutes" to estimatedManualMinutes,
                "shot_count" to shotCount,
            ),
        )
    }

    override fun logPaywallShown(source: PaywallSource) {
        logEvent(
            ProTrialAnalytics.EVENT_PAYWALL_SHOWN,
            mapOf("source" to source.analyticsValue),
        )
    }

    override fun logUpgradeStarted(productId: String, source: PaywallSource?) {
        logEvent(
            ProTrialAnalytics.EVENT_UPGRADE_STARTED,
            mapOf(
                "product_id" to productId,
                "source" to (source?.analyticsValue ?: "unknown"),
            ),
        )
    }

    override fun logUpgradeCompleted(productId: String, tier: String, source: PaywallSource?) {
        logEvent(
            ProTrialAnalytics.EVENT_UPGRADE_COMPLETED,
            mapOf(
                "product_id" to productId,
                "tier" to tier,
                "source" to (source?.analyticsValue ?: "unknown"),
            ),
        )
    }

    companion object {
        private const val TAG = "ProTrialAnalytics"
    }
}
