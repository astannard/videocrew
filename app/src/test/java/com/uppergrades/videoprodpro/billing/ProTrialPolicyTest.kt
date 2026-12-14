package com.uppergrades.videoprodpro.billing

import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.analytics.ProTrialAnalytics
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiEngineUsed
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.AiScriptRequest
import com.uppergrades.videoprodpro.domain.AiScriptService
import com.uppergrades.videoprodpro.domain.HookVariation
import com.uppergrades.videoprodpro.domain.ManagedAiHttpException
import com.uppergrades.videoprodpro.domain.ManagedAiProxyCodec
import com.uppergrades.videoprodpro.domain.ManagedAiProxyResponse
import com.uppergrades.videoprodpro.domain.ManagedAiTransport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProTrialPolicyTest {

    @Test
    fun trialAllowance_decrementsOnSuccessAndCapsAtFive() {
        var state = TrialAllowanceState()

        for (run in 1..ProTrialPolicy.MAX_TRIAL_RUNS) {
            val (nextState, decision) = ProTrialPolicy.commitTrialRunResult(
                state = state,
                action = AiScriptAction.GENERATE_FROM_IDEA,
                sceneKey = "scene-$run",
                succeeded = true,
            )
            assertTrue(decision.allowed)
            assertTrue(decision.consumesRun)
            assertEquals(run, decision.trialRunNumber)
            assertEquals(run, nextState.effectiveTrialRunsUsed)
            assertEquals(ProTrialPolicy.MAX_TRIAL_RUNS - run, decision.remainingAfter)
            assertEquals(ProTrialPolicy.MAX_TRIAL_RUNS - run, nextState.remainingRuns)
            state = nextState
        }

        // 6th run must be blocked and cap strictly at 5
        val (afterSixth, sixthDecision) = ProTrialPolicy.commitTrialRunResult(
            state = state,
            action = AiScriptAction.GENERATE_FROM_IDEA,
            sceneKey = "scene-6",
            succeeded = true,
        )
        assertFalse(sixthDecision.allowed)
        assertFalse(sixthDecision.consumesRun)
        assertEquals(5, afterSixth.effectiveTrialRunsUsed)
        assertEquals(0, afterSixth.remainingRuns)
    }

    @Test
    fun trialAllowance_failureNeverDecrements() {
        val initial = TrialAllowanceState(accountTrialRunsUsed = 2, deviceTrialRunsUsed = 2)

        val (afterFailure, decision) = ProTrialPolicy.commitTrialRunResult(
            state = initial,
            action = AiScriptAction.GENERATE_FROM_IDEA,
            sceneKey = "failed-scene",
            succeeded = false,
        )

        assertFalse(decision.consumesRun)
        assertNull(decision.trialRunNumber)
        assertEquals(2, afterFailure.accountTrialRunsUsed)
        assertEquals(2, afterFailure.deviceTrialRunsUsed)
        assertEquals(3, afterFailure.remainingRuns)
        assertFalse("failed-scene" in afterFailure.registeredTrialSceneKeys)
    }

    @Test
    fun trialAllowance_upstreamFailureViaAiScriptServiceNeverSyncsDecrement() = runTest {
        var quotaCallbackCount = 0
        val failingTransport = object : ManagedAiTransport {
            override suspend fun generateScript(
                endpointUrl: String,
                request: AiScriptRequest,
                entitlement: UserEntitlement,
            ): Result<ManagedAiProxyResponse> = Result.failure(
                ManagedAiHttpException(
                    statusCode = 503,
                    errorCode = "UPSTREAM_AI_UNAVAILABLE",
                    message = "Cloud AI busy",
                ),
            )
        }

        val service = AiScriptService(
            managedAiTransport = failingTransport,
            defaultManagedEndpointUrl = { "https://example.run.app/generateScript" },
        )

        val result = service.runAction(
            request = AiScriptRequest(
                action = AiScriptAction.GENERATE_FROM_IDEA,
                topicOrTitle = "Lighting setup",
            ),
            settings = TeleprompterSettings(
                aiEngineMode = TeleprompterSettings.AI_ENGINE_MANAGED_CLOUD,
            ),
            entitlement = UserEntitlement(
                tier = SubscriptionTier.FREE,
                quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 2, limit = 5),
            ),
            onQuotaUpdated = { quotaCallbackCount++ },
        )

        assertTrue(result.isFailure)
        assertEquals(0, quotaCallbackCount)
    }

    @Test
    fun trialAllowance_deviceHashReuseBlocksResetAcrossReinstallOrNewAccount() {
        // Fresh account (0 runs) on a device that already used all 5 runs -> blocked immediately
        val exhaustedDeviceState = TrialAllowanceState(
            accountTrialRunsUsed = 0,
            deviceTrialRunsUsed = 5,
        )
        val exhaustedDecision = ProTrialPolicy.evaluateTrialRun(
            state = exhaustedDeviceState,
            action = AiScriptAction.GENERATE_FROM_IDEA,
            sceneKey = "new-account-scene",
        )
        assertFalse(exhaustedDecision.allowed)
        assertEquals(0, exhaustedDecision.remainingAfter)

        // Fresh account on a device that previously used 3 runs -> picks up at run 4
        val partialDeviceState = TrialAllowanceState(
            accountTrialRunsUsed = 0,
            deviceTrialRunsUsed = 3,
        )
        val (afterRun, decision) = ProTrialPolicy.commitTrialRunResult(
            state = partialDeviceState,
            action = AiScriptAction.GENERATE_FROM_IDEA,
            sceneKey = "scene-4",
            succeeded = true,
        )
        assertTrue(decision.allowed)
        assertEquals(4, decision.trialRunNumber)
        assertEquals(4, afterRun.accountTrialRunsUsed)
        assertEquals(4, afterRun.deviceTrialRunsUsed)
        assertEquals(1, afterRun.remainingRuns)

        // Device hash is deterministic and distinct per device
        val hashA1 = ProTrialPolicy.hashDeviceIdentifier("com.uppergrades.videocrew", "android-id-123")
        val hashA2 = ProTrialPolicy.hashDeviceIdentifier("com.uppergrades.videocrew", "android-id-123")
        val hashB = ProTrialPolicy.hashDeviceIdentifier("com.uppergrades.videocrew", "android-id-999")
        assertEquals(64, hashA1.length)
        assertEquals(hashA1, hashA2)
        assertNotEquals(hashA1, hashB)
    }

    @Test
    fun trialAllowance_rewritesTightenPolishAndHooksOnTrialScriptDoNotConsumeAnotherRun() {
        // Complete run 5 and register its sceneKey
        val beforeRun5 = TrialAllowanceState(accountTrialRunsUsed = 4, deviceTrialRunsUsed = 4)
        val (afterRun5, run5Decision) = ProTrialPolicy.commitTrialRunResult(
            state = beforeRun5,
            action = AiScriptAction.GENERATE_FROM_IDEA,
            sceneKey = "trial-script-5",
            succeeded = true,
        )
        assertTrue(run5Decision.allowed)
        assertEquals(5, run5Decision.trialRunNumber)
        assertEquals(0, afterRun5.remainingRuns)

        // All follow-up actions on that script remain allowed and do not burn another run
        val followUps = listOf(
            AiScriptAction.REVISE_SCRIPT,
            AiScriptAction.TIGHTEN_TO_DURATION,
            AiScriptAction.POLISH_DELIVERY,
            AiScriptAction.GENERATE_HOOKS,
        )
        var currentState = afterRun5
        for (action in followUps) {
            val (nextState, decision) = ProTrialPolicy.commitTrialRunResult(
                state = currentState,
                action = action,
                sceneKey = "trial-script-5",
                succeeded = true,
            )
            assertTrue("Expected $action to be allowed on registered trial script", decision.allowed)
            assertFalse("Expected $action NOT to consume a trial run", decision.consumesRun)
            assertTrue(decision.isFollowUpOnTrialScript)
            assertEquals(5, nextState.effectiveTrialRunsUsed)
            currentState = nextState
        }

        // Starting a brand-new script is still blocked
        val newScriptDecision = ProTrialPolicy.evaluateTrialRun(
            state = currentState,
            action = AiScriptAction.GENERATE_FROM_IDEA,
            sceneKey = "trial-script-6",
        )
        assertFalse(newScriptDecision.allowed)
    }

    @Test
    fun aiScriptService_trialFollowUpHooksSendDeviceHashAndBypassZeroCreditGate() = runTest {
        val deviceHash = ProTrialPolicy.hashDeviceIdentifier("com.uppergrades.videocrew", "dev-42")
        var capturedPayload = ""
        val fakeTransport = object : ManagedAiTransport {
            override suspend fun generateScript(
                endpointUrl: String,
                request: AiScriptRequest,
                entitlement: UserEntitlement,
            ): Result<ManagedAiProxyResponse> {
                capturedPayload = ManagedAiProxyCodec.encodeRequest(request, entitlement)
                return Result.success(
                    ManagedAiProxyResponse(
                        vpmlScript = "Curiosity | Hook one\nCommon Mistake | Hook two\nDirect Promise | Hook three",
                        suggestedTitle = "Test",
                        hooks = listOf(
                            HookVariation("Curiosity", "Hook one"),
                            HookVariation("Common Mistake", "Hook two"),
                            HookVariation("Direct Promise", "Hook three"),
                        ),
                        quota = AiQuotaSnapshot(
                            tier = SubscriptionTier.FREE,
                            used = 5,
                            limit = 5,
                            isServerSynced = true,
                            trialRunsUsed = 5,
                            consumedTrialRun = false,
                        ),
                    ),
                )
            }
        }

        val service = AiScriptService(
            managedAiTransport = fakeTransport,
            defaultManagedEndpointUrl = { "https://example.run.app/generateScript" },
        )

        val result = service.runAction(
            request = AiScriptRequest(
                action = AiScriptAction.GENERATE_HOOKS,
                topicOrTitle = "Test",
                notesOrScript = "<shot id=\"1\">Line</shot>",
                sceneQuotaKey = "trial-script-5",
                isTrialFollowUp = true,
            ),
            settings = TeleprompterSettings(aiEngineMode = TeleprompterSettings.AI_ENGINE_AUTO),
            entitlement = UserEntitlement(
                tier = SubscriptionTier.FREE,
                quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 5, limit = 5),
                deviceHash = deviceHash,
            ),
        ).getOrThrow()

        assertEquals(AiEngineUsed.MANAGED_CLOUD, result.engineUsed)
        assertEquals(3, result.hooks.size)
        assertTrue(capturedPayload.contains("\"deviceHash\":\"$deviceHash\""))
        assertEquals(false, result.quota?.consumedTrialRun)
    }

    @Test
    fun timeSavedEstimator_calculatesCalmEstimateWithNoExclamationMarks() {
        assertEquals(10, TrialTimeSavedEstimator.estimateManualMinutes(1))
        assertEquals(10, TrialTimeSavedEstimator.estimateManualMinutes(3))
        assertEquals(12, TrialTimeSavedEstimator.estimateManualMinutes(4))
        assertEquals(24, TrialTimeSavedEstimator.estimateManualMinutes(8))

        val message = TrialTimeSavedEstimator.formatCalmMessage(elapsedSeconds = 40, shotCount = 8)
        assertEquals(
            "This script took 40 seconds. Writing and directing it by hand usually takes about 24 minutes.",
            message,
        )
        assertFalse("Time-saved card must stay calm with no exclamation marks", message.contains("!"))
    }

    @Test
    fun upgradePrompts_andPostTrialLockBehavior() {
        assertEquals("3 of 5 Pro scripts left", ProTrialPolicy.formatRemainingRunsChip(3, 5))
        assertEquals("0 of 5 Pro scripts left", ProTrialPolicy.formatRemainingRunsChip(0, 5))

        assertFalse(ProTrialPolicy.shouldShowSoftUpgradeBanner(2))
        assertTrue(ProTrialPolicy.shouldShowSoftUpgradeBanner(3))
        assertFalse(ProTrialPolicy.shouldShowSoftUpgradeBanner(4))

        assertFalse(ProTrialPolicy.shouldShowFullPaywall(4))
        assertTrue(ProTrialPolicy.shouldShowFullPaywall(5))

        val activeTrial = UserEntitlement(
            tier = SubscriptionTier.FREE,
            quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 2, limit = 5),
        )
        assertTrue(activeTrial.hasActiveProTrial)
        assertTrue(activeTrial.hasProFeatures)
        assertTrue(ProTrialPolicy.canAccessAiScripting(activeTrial, TeleprompterSettings()))

        val exhaustedTrial = UserEntitlement(
            tier = SubscriptionTier.FREE,
            quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 5, limit = 5),
        )
        assertFalse(exhaustedTrial.hasActiveProTrial)
        assertFalse(exhaustedTrial.hasProFeatures)
        assertFalse(ProTrialPolicy.canAccessAiScripting(exhaustedTrial, TeleprompterSettings()))

        // BYOK Gemini, On-Device Nano, and Offline Director remain available after trial exhaustion
        assertTrue(
            ProTrialPolicy.canAccessAiScripting(
                exhaustedTrial,
                TeleprompterSettings(geminiApiKey = "AIza-user-key"),
            ),
        )
        assertTrue(
            ProTrialPolicy.canAccessAiScripting(
                exhaustedTrial,
                TeleprompterSettings(aiEngineMode = TeleprompterSettings.AI_ENGINE_ON_DEVICE),
            ),
        )
        assertTrue(
            ProTrialPolicy.canAccessAiScripting(
                exhaustedTrial,
                TeleprompterSettings(aiEngineMode = TeleprompterSettings.AI_ENGINE_OFFLINE),
            ),
        )
    }

    @Test
    fun analytics_capturesAllRequiredProTrialEvents() {
        val events = mutableListOf<String>()
        val recorder = object : ProTrialAnalytics {
            override fun logTrialRunUsed(runNumber: Int, remaining: Int, action: String) {
                events.add("${ProTrialAnalytics.EVENT_TRIAL_RUN_USED}:$runNumber:$remaining")
            }

            override fun logTrialTimeSavedShown(
                runNumber: Int,
                elapsedSeconds: Int,
                estimatedManualMinutes: Int,
                shotCount: Int,
            ) {
                events.add("${ProTrialAnalytics.EVENT_TRIAL_TIME_SAVED_SHOWN}:$runNumber:$estimatedManualMinutes")
            }

            override fun logPaywallShown(source: PaywallSource) {
                events.add("${ProTrialAnalytics.EVENT_PAYWALL_SHOWN}:${source.analyticsValue}")
            }

            override fun logUpgradeStarted(productId: String, source: PaywallSource?) {
                events.add("${ProTrialAnalytics.EVENT_UPGRADE_STARTED}:$productId:${source?.analyticsValue}")
            }

            override fun logUpgradeCompleted(productId: String, tier: String, source: PaywallSource?) {
                events.add("${ProTrialAnalytics.EVENT_UPGRADE_COMPLETED}:$productId:$tier:${source?.analyticsValue}")
            }
        }

        recorder.logTrialRunUsed(3, 2, AiScriptAction.GENERATE_FROM_IDEA.name)
        recorder.logTrialTimeSavedShown(3, 40, 24, 8)
        recorder.logPaywallShown(PaywallSource.RUN_3)
        recorder.logPaywallShown(PaywallSource.RUN_5)
        recorder.logPaywallShown(PaywallSource.LOCKED_BUTTON)
        recorder.logUpgradeStarted(BillingCatalog.PRODUCT_STUDIO_ANNUAL, PaywallSource.RUN_5)
        recorder.logUpgradeCompleted(BillingCatalog.PRODUCT_STUDIO_ANNUAL, "Pro", PaywallSource.RUN_5)

        assertEquals(
            listOf(
                "trial_run_used:3:2",
                "trial_time_saved_shown:3:24",
                "paywall_shown:run3",
                "paywall_shown:run5",
                "paywall_shown:locked_button",
                "upgrade_started:videocrew_pro_annual:run5",
                "upgrade_completed:videocrew_pro_annual:Pro:run5",
            ),
            events,
        )
    }

    @Test
    fun canAccessStudioPolish_requiresPaidProOrDebugPreview() {
        val freeEntitlement = UserEntitlement(tier = SubscriptionTier.FREE)
        val paidProEntitlement = UserEntitlement(tier = SubscriptionTier.STUDIO)
        val legacyProEntitlement = UserEntitlement(tier = SubscriptionTier.PRO)
        val defaultSettings = TeleprompterSettings()
        val debugPreviewSettings = TeleprompterSettings(debugProPreviewEnabled = true)

        assertFalse(ProTrialPolicy.canAccessStudioPolish(freeEntitlement, defaultSettings, isDebugBuild = false))
        assertFalse(ProTrialPolicy.canAccessStudioPolish(freeEntitlement, debugPreviewSettings, isDebugBuild = false))
        assertTrue(ProTrialPolicy.canAccessStudioPolish(freeEntitlement, debugPreviewSettings, isDebugBuild = true))
        assertTrue(ProTrialPolicy.canAccessStudioPolish(paidProEntitlement, defaultSettings, isDebugBuild = false))
        assertTrue(ProTrialPolicy.canAccessStudioPolish(legacyProEntitlement, defaultSettings, isDebugBuild = false))
    }

    @Test
    fun evaluateAssemblyProPolish_standardCutHasNoProFeatures() {
        val summary = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = false,
            includedShotCount = 3,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            hasIntro = false,
            hasOutro = false,
        )

        assertFalse(summary.hasProPolish)
        assertTrue(summary.enabledFeatures.isEmpty())
    }

    @Test
    fun evaluateAssemblyProPolish_ignoresSingleShotColorMatchAndDetectsAllProOptions() {
        val singleShotSummary = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = true,
            includedShotCount = 1,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            hasIntro = false,
            hasOutro = false,
        )
        assertFalse(singleShotSummary.hasProPolish)

        val fullPolish = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = true,
            includedShotCount = 3,
            skinRednessReduction = 0.25f,
            warmth = 0.1f,
            matchAudioLoudness = true,
            windFilterEnabled = true,
            hasMusic = true,
            burnCaptions = true,
            hasIntro = true,
            hasOutro = true,
        )
        assertTrue(fullPolish.hasProPolish)
        assertEquals(6, fullPolish.enabledFeatures.size)
        assertTrue(fullPolish.enabledFeatures.any { it.contains("Color Match") })
        assertTrue(fullPolish.enabledFeatures.any { it.contains("Skin Tone") })
        assertTrue(fullPolish.enabledFeatures.any { it.contains("Audio Polish") })
        assertTrue(fullPolish.enabledFeatures.any { it.contains("Background Music") })
        assertTrue(fullPolish.enabledFeatures.any { it.contains("Burned-in Captions") })
        assertTrue(fullPolish.enabledFeatures.any { it.contains("Intro & Outro") })
    }

    @Test
    fun exportMilestoneNudge_triggersAtSecondExportForFreeUsersUntilDismissed() {
        assertFalse(
            ProTrialPolicy.shouldShowExportMilestoneNudge(
                completedExportsCount = 1,
                nudgeDismissed = false,
                hasStudioPolishPro = false,
            ),
        )
        assertTrue(
            ProTrialPolicy.shouldShowExportMilestoneNudge(
                completedExportsCount = 2,
                nudgeDismissed = false,
                hasStudioPolishPro = false,
            ),
        )
        assertFalse(
            ProTrialPolicy.shouldShowExportMilestoneNudge(
                completedExportsCount = 2,
                nudgeDismissed = true,
                hasStudioPolishPro = false,
            ),
        )
        assertFalse(
            ProTrialPolicy.shouldShowExportMilestoneNudge(
                completedExportsCount = 3,
                nudgeDismissed = false,
                hasStudioPolishPro = true,
            ),
        )
    }
}
