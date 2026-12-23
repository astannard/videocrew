package com.uppergrades.videoprodpro.billing

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiScriptAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Pure domain state for the 5-run lifetime Pro trial allowance (unit-testable without Android).
 */
data class TrialAllowanceState(
    val accountTrialRunsUsed: Int = 0,
    val deviceTrialRunsUsed: Int = 0,
    val registeredTrialSceneKeys: Set<String> = emptySet(),
) {
    val effectiveTrialRunsUsed: Int
        get() = ProTrialPolicy.effectiveTrialRunsUsed(accountTrialRunsUsed, deviceTrialRunsUsed)

    val remainingRuns: Int
        get() = (ProTrialPolicy.MAX_TRIAL_RUNS - effectiveTrialRunsUsed).coerceAtLeast(0)
}

data class TrialRunDecision(
    val allowed: Boolean,
    val consumesRun: Boolean,
    val effectiveUsedAfter: Int,
    val remainingAfter: Int,
    val trialRunNumber: Int? = null,
    val isFollowUpOnTrialScript: Boolean = false,
)

/**
 * Summary of which VideoCrew Pro Studio Polish options are currently active in Assembly Studio.
 */
data class AssemblyProPolishSummary(
    val enabledFeatures: List<String> = emptyList(),
) {
    val hasProPolish: Boolean get() = enabledFeatures.isNotEmpty()
}

/**
 * Canonical client-side rules for VideoCrew's 5-run lifetime Pro trial.
 * Server-side Firestore + Cloud Function enforces the exact same rules authoritatively.
 */
object ProTrialPolicy {
    const val MAX_TRIAL_RUNS = BillingCatalog.FREE_TRIAL_SCRIPT_LIMIT
    const val SOFT_UPGRADE_BANNER_RUN = 3

    fun isNewScriptRunAction(action: AiScriptAction): Boolean =
        action == AiScriptAction.GENERATE_FROM_IDEA || action == AiScriptAction.AUTO_DIRECT_SHOTS

    fun isFollowUpAction(action: AiScriptAction): Boolean =
        action == AiScriptAction.REVISE_SCRIPT ||
            action == AiScriptAction.TIGHTEN_TO_DURATION ||
            action == AiScriptAction.POLISH_DELIVERY ||
            action == AiScriptAction.GENERATE_HOOKS

    fun effectiveTrialRunsUsed(accountRunsUsed: Int, deviceRunsUsed: Int): Int =
        maxOf(0, accountRunsUsed, deviceRunsUsed)

    /**
     * Evaluates whether a Free user can run [action] on [sceneKey] under the Pro trial.
     * - New script runs (`GENERATE_FROM_IDEA`, `AUTO_DIRECT_SHOTS`) require `< 5` lifetime runs.
     * - Rewrites, voice rewrites, scene edits, tighten/polish, and 3 opening hooks on a trial
     *   script NEVER consume another run (even immediately after run 5 completes).
     */
    fun evaluateTrialRun(
        state: TrialAllowanceState,
        action: AiScriptAction,
        sceneKey: String? = null,
    ): TrialRunDecision {
        val used = state.effectiveTrialRunsUsed
        val remaining = (MAX_TRIAL_RUNS - used).coerceAtLeast(0)
        val normalizedKey = sceneKey?.trim().orEmpty()
        val isRegisteredTrialScript = normalizedKey.isNotEmpty() &&
            normalizedKey in state.registeredTrialSceneKeys

        if (isFollowUpAction(action)) {
            val allowed = isRegisteredTrialScript || used < MAX_TRIAL_RUNS
            return TrialRunDecision(
                allowed = allowed,
                consumesRun = false,
                effectiveUsedAfter = used,
                remainingAfter = remaining,
                trialRunNumber = null,
                isFollowUpOnTrialScript = allowed,
            )
        }

        if (used >= MAX_TRIAL_RUNS) {
            return TrialRunDecision(
                allowed = false,
                consumesRun = false,
                effectiveUsedAfter = used,
                remainingAfter = 0,
                trialRunNumber = null,
                isFollowUpOnTrialScript = false,
            )
        }

        val nextUsed = (used + 1).coerceAtMost(MAX_TRIAL_RUNS)
        return TrialRunDecision(
            allowed = true,
            consumesRun = true,
            effectiveUsedAfter = nextUsed,
            remainingAfter = (MAX_TRIAL_RUNS - nextUsed).coerceAtLeast(0),
            trialRunNumber = nextUsed,
            isFollowUpOnTrialScript = false,
        )
    }

    /**
     * Applies the outcome of a generation attempt to [state].
     * Failures NEVER decrement the allowance.
     */
    fun commitTrialRunResult(
        state: TrialAllowanceState,
        action: AiScriptAction,
        sceneKey: String?,
        succeeded: Boolean,
    ): Pair<TrialAllowanceState, TrialRunDecision> {
        val decision = evaluateTrialRun(state, action, sceneKey)
        if (!succeeded || !decision.allowed) {
            val unchangedDecision = decision.copy(
                allowed = decision.allowed,
                consumesRun = false,
                effectiveUsedAfter = state.effectiveTrialRunsUsed,
                remainingAfter = state.remainingRuns,
                trialRunNumber = null,
            )
            return state to unchangedDecision
        }

        if (!decision.consumesRun) {
            return state to decision
        }

        val nextUsed = decision.effectiveUsedAfter.coerceAtMost(MAX_TRIAL_RUNS)
        val normalizedKey = sceneKey?.trim().orEmpty()
        val nextKeys = if (normalizedKey.isNotEmpty()) {
            state.registeredTrialSceneKeys + normalizedKey
        } else {
            state.registeredTrialSceneKeys
        }
        val nextState = state.copy(
            accountTrialRunsUsed = maxOf(state.accountTrialRunsUsed, nextUsed),
            deviceTrialRunsUsed = maxOf(state.deviceTrialRunsUsed, nextUsed),
            registeredTrialSceneKeys = nextKeys,
        )
        return nextState to decision
    }

    fun formatRemainingRunsChip(
        remaining: Int,
        limit: Int = MAX_TRIAL_RUNS,
    ): String {
        val safeLimit = limit.coerceAtLeast(1)
        val safeRemaining = remaining.coerceIn(0, safeLimit)
        return "$safeRemaining of $safeLimit Pro scripts left"
    }

    fun shouldShowSoftUpgradeBanner(trialRunNumber: Int?): Boolean =
        trialRunNumber == SOFT_UPGRADE_BANNER_RUN

    fun shouldShowFullPaywall(trialRunNumber: Int?): Boolean =
        (trialRunNumber ?: 0) >= MAX_TRIAL_RUNS

    /**
     * Returns true when the user has explicitly configured their own BYOK Gemini API key or
     * opted into On-Device Gemini Nano / Offline Director, which stay available after the
     * 5 cloud trial runs are exhausted.
     */
    fun hasByokOrLocalOverride(settings: TeleprompterSettings): Boolean {
        if (settings.geminiApiKey.trim().isNotBlank()) return true
        return settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_ON_DEVICE ||
            settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_OFFLINE
    }

    fun canAccessAiScripting(
        entitlement: UserEntitlement,
        settings: TeleprompterSettings,
    ): Boolean = entitlement.hasProFeatures || hasByokOrLocalOverride(settings)

    /**
     * Google Drive `VideoCrew` folder sync is a VideoCrew Pro feature.
     * In release builds it strictly requires a paid Pro entitlement (`hasPaidPro`).
     * In debug builds, developers can toggle [TeleprompterSettings.debugProPreviewEnabled] in
     * Settings to verify both locked (Free) and unlocked (Pro) flows without Play Billing.
     */
    fun canAccessGoogleDriveSync(
        entitlement: UserEntitlement,
        settings: TeleprompterSettings,
        isDebugBuild: Boolean = false,
    ): Boolean = entitlement.hasPaidPro || (isDebugBuild && settings.debugProPreviewEnabled)

    /**
     * Multi-project workspaces (e.g. separate brands like uppergrades.com & videocrew.app with
     * per-project intros, outros, music, and voices) are a VideoCrew Pro feature.
     * Free users stay on the default "My Videos" project.
     */
    fun canAccessProjects(
        entitlement: UserEntitlement,
        settings: TeleprompterSettings,
        isDebugBuild: Boolean = false,
    ): Boolean = entitlement.hasPaidPro || (isDebugBuild && settings.debugProPreviewEnabled)

    const val EXPORT_MILESTONE_NUDGE_THRESHOLD = 2

    /**
     * Assembly Studio Polish (burned-in captions + .srt, color matching, skin tone/warmth LUTs,
     * audio loudness/wind polish, ducked music beds, and branded intro/outro clips) is previewable
     * by everyone and exported with VideoCrew Pro. Basic stitching, trimming, auto-crop silence,
     * and clean unwatermarked exports remain free forever.
     */
    fun canAccessStudioPolish(
        entitlement: UserEntitlement,
        settings: TeleprompterSettings,
        isDebugBuild: Boolean = false,
    ): Boolean = entitlement.hasPaidPro || (isDebugBuild && settings.debugProPreviewEnabled)

    fun evaluateAssemblyProPolish(
        matchColorAcrossShots: Boolean,
        includedShotCount: Int,
        skinRednessReduction: Float,
        warmth: Float,
        matchAudioLoudness: Boolean,
        windFilterEnabled: Boolean,
        hasMusic: Boolean,
        burnCaptions: Boolean,
        exportCaptionFile: Boolean = false,
        hasIntro: Boolean,
        hasOutro: Boolean,
        hasHookTitle: Boolean = false,
        hasHookTitleBehindPerson: Boolean = false,
        voiceIsolationEnabled: Boolean = false,
    ): AssemblyProPolishSummary {
        val features = buildList {
            if (hasHookTitle) {
                add(
                    if (hasHookTitleBehindPerson) {
                        "Opening Hook Title (3D Behind Person)"
                    } else {
                        "Opening Hook Title (3D)"
                    },
                )
            }
            if (matchColorAcrossShots && includedShotCount >= 2) {
                add("Color Match across shots")
            }
            if (kotlin.math.abs(skinRednessReduction) > 0.01f || kotlin.math.abs(warmth) > 0.01f) {
                add("Skin Tone & Warmth color grade")
            }
            if (matchAudioLoudness || windFilterEnabled || voiceIsolationEnabled) {
                val parts = buildList {
                    if (matchAudioLoudness) add("loudness match")
                    if (windFilterEnabled) add("wind filter")
                    if (voiceIsolationEnabled) add("voice isolation")
                }
                add("Audio Polish (${parts.joinToString(", ")})")
            }
            if (hasMusic) {
                add("Background Music (auto-ducking)")
            }
            if (burnCaptions) {
                add("Burned-in Captions + .SRT / .VTT")
            } else if (exportCaptionFile) {
                add("Captions File (.SRT / .VTT)")
            }
            if (hasIntro && hasOutro) {
                add("Branded Intro & Outro clips")
            } else if (hasIntro) {
                add("Branded Intro clip")
            } else if (hasOutro) {
                add("Branded Outro clip")
            }
        }
        return AssemblyProPolishSummary(enabledFeatures = features)
    }

    fun shouldShowExportMilestoneNudge(
        completedExportsCount: Int,
        nudgeDismissed: Boolean,
        hasStudioPolishPro: Boolean,
    ): Boolean = !hasStudioPolishPro &&
        !nudgeDismissed &&
        completedExportsCount >= EXPORT_MILESTONE_NUDGE_THRESHOLD

    fun hashDeviceIdentifier(
        applicationId: String,
        rawDeviceId: String,
    ): String {
        val input = "videocrew-device-v1:${applicationId.trim()}:${rawDeviceId.trim()}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }
}

/**
 * Computes calm, grounded time-saved copy after each Pro trial script run.
 * Uses ~3 minutes per shot with a 10-minute minimum, with no hype and no exclamation marks.
 */
object TrialTimeSavedEstimator {
    const val MINUTES_PER_SHOT = 3
    const val MIN_MANUAL_MINUTES = 10

    fun estimateManualMinutes(shotCount: Int): Int {
        val safeShots = shotCount.coerceAtLeast(1)
        return maxOf(MIN_MANUAL_MINUTES, safeShots * MINUTES_PER_SHOT)
    }

    fun formatElapsedDuration(elapsedSeconds: Int): String {
        val safeSec = elapsedSeconds.coerceAtLeast(1)
        return when {
            safeSec < 60 -> if (safeSec == 1) "1 second" else "$safeSec seconds"
            safeSec % 60 == 0 -> {
                val mins = safeSec / 60
                if (mins == 1) "1 minute" else "$mins minutes"
            }
            else -> {
                val mins = safeSec / 60
                val secs = safeSec % 60
                val minPart = if (mins == 1) "1 minute" else "$mins minutes"
                val secPart = if (secs == 1) "1 second" else "$secs seconds"
                "$minPart $secPart"
            }
        }
    }

    fun formatCalmMessage(
        elapsedSeconds: Int,
        shotCount: Int,
    ): String {
        val elapsedLabel = formatElapsedDuration(elapsedSeconds)
        val manualMinutes = estimateManualMinutes(shotCount)
        return "This script took $elapsedLabel. Writing and directing it by hand usually takes about $manualMinutes minutes."
    }
}

interface DeviceHashProvider {
    fun getDeviceHash(fallbackInstallId: String = ""): String
}

/**
 * Computes a stable, privacy-preserving SHA-256 device hash from Android's app-scoped
 * `ANDROID_ID` (survives app reinstalls and new Firebase anonymous accounts on API 26+).
 */
class AndroidDeviceHashProvider(
    context: Context,
) : DeviceHashProvider {
    private val appContext = context.applicationContext

    @SuppressLint("HardwareIds")
    override fun getDeviceHash(fallbackInstallId: String): String {
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim().orEmpty()
        val rawId = androidId.ifBlank { fallbackInstallId.trim() }
        if (rawId.isBlank()) return ""
        return ProTrialPolicy.hashDeviceIdentifier(
            applicationId = BuildConfig.APPLICATION_ID,
            rawDeviceId = rawId,
        )
    }
}
