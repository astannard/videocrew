package com.uppergrades.videoprodpro.billing

import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiEngineUsed
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.AiScriptRequest
import com.uppergrades.videoprodpro.domain.AiScriptService
import com.uppergrades.videoprodpro.domain.AiTone
import com.uppergrades.videoprodpro.domain.ManagedAiHttpException
import com.uppergrades.videoprodpro.domain.ManagedAiProxyCodec
import com.uppergrades.videoprodpro.domain.ManagedAiProxyResponse
import com.uppergrades.videoprodpro.domain.ManagedAiQuotaExceededException
import com.uppergrades.videoprodpro.domain.ManagedAiTransport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingAndManagedAiTest {

    @Test
    fun quotaPolicy_freeTierTracksFiveTrialScripts() {
        val fresh = QuotaPolicy.computeEffectiveQuota(
            tier = SubscriptionTier.FREE,
            freeTrialUsed = 2,
            studioMonthlyUsed = 0,
            studioResetAtEpochMs = 0L,
            nowEpochMs = 1_000_000L,
            isServerSynced = true,
        )
        assertEquals(3, fresh.remaining)
        assertFalse(fresh.isExhausted)
        assertTrue(fresh.badgeSummary().contains("3/5"))

        val exhausted = QuotaPolicy.computeEffectiveQuota(
            tier = SubscriptionTier.FREE,
            freeTrialUsed = 5,
            studioMonthlyUsed = 0,
            studioResetAtEpochMs = 0L,
            nowEpochMs = 1_000_000L,
            isServerSynced = true,
        )
        assertEquals(0, exhausted.remaining)
        assertTrue(exhausted.isExhausted)
        assertTrue(exhausted.badgeSummary().contains("Upgrade"))
    }

    @Test
    fun quotaPolicy_studioResetsAutomaticallyWhenWindowExpires() {
        val now = 10_000_000L
        val activeWindow = QuotaPolicy.computeEffectiveQuota(
            tier = SubscriptionTier.STUDIO,
            freeTrialUsed = 5,
            studioMonthlyUsed = 42,
            studioResetAtEpochMs = now + 5_000_000L,
            nowEpochMs = now,
            isServerSynced = true,
        )
        assertEquals(158, activeWindow.remaining)
        assertFalse(activeWindow.isExhausted)
        assertTrue(activeWindow.badgeSummary().contains("158/200"))

        val expiredWindow = QuotaPolicy.computeEffectiveQuota(
            tier = SubscriptionTier.STUDIO,
            freeTrialUsed = 5,
            studioMonthlyUsed = 200,
            studioResetAtEpochMs = now - 1_000L,
            nowEpochMs = now,
            isServerSynced = true,
        )
        assertEquals(0, expiredWindow.used)
        assertEquals(200, expiredWindow.remaining)
        assertFalse(expiredWindow.isExhausted)
        assertEquals(now + BillingCatalog.MONTHLY_RESET_WINDOW_MS, expiredWindow.resetAtEpochMs)
    }

    @Test
    fun quotaPolicy_resolveHighestTierPrioritizesStudioOverPro() {
        assertEquals(SubscriptionTier.FREE, QuotaPolicy.resolveHighestTier(emptyList()))
        assertEquals(
            SubscriptionTier.PRO,
            QuotaPolicy.resolveHighestTier(listOf(BillingCatalog.PRODUCT_PRO_UNLOCK)),
        )
        assertEquals(
            SubscriptionTier.STUDIO,
            QuotaPolicy.resolveHighestTier(
                listOf(
                    BillingCatalog.PRODUCT_PRO_UNLOCK,
                    BillingCatalog.PRODUCT_STUDIO_ANNUAL,
                ),
            ),
        )
    }

    @Test
    fun managedAiProxyCodec_encodesRequestAndDecodesSuccessResponse() {
        val request = AiScriptRequest(
            action = AiScriptAction.GENERATE_FROM_IDEA,
            topicOrTitle = "Outdoor Wind Audio Fix",
            notesOrScript = "- Clip mic lower\n- Enable 85Hz wind filter",
            targetDurationSec = 45,
            tone = AiTone.WARM_CONFIDENT,
            targetWpm = 145,
            targetSecondsPerCut = 4.0f,
        )
        val entitlement = UserEntitlement(
            tier = SubscriptionTier.STUDIO,
            activeProductId = BillingCatalog.PRODUCT_STUDIO_MONTHLY,
            activePurchaseToken = "play-token-1234567890",
            installId = "install-abc",
        )

        val encoded = ManagedAiProxyCodec.encodeRequest(request, entitlement)
        assertTrue(encoded.contains("GENERATE_FROM_IDEA"))
        assertTrue(encoded.contains("Outdoor Wind Audio Fix"))
        assertTrue(encoded.contains("play-token-1234567890"))
        assertTrue(encoded.contains("install-abc"))

        val fakeServerJson = """
            {
              "vpmlScript": "---\ntitle: Clean Outdoor Audio\ncamera: front\n---\n<shot id=\"1\" title=\"Hook\" zoom=\"1.0x\">\n  Wind ruins more videos than bad lighting.\n</shot>",
              "suggestedTitle": "Clean Outdoor Audio",
              "modelUsed": "gemini-flash-lite-latest",
              "quota": {
                "tier": "STUDIO",
                "used": 12,
                "limit": 200,
                "remaining": 188,
                "resetAtEpochMs": 1900000000000
              }
            }
        """.trimIndent()

        val decoded = ManagedAiProxyCodec.decodeSuccessResponse(fakeServerJson, "Fallback").getOrThrow()
        assertEquals("Clean Outdoor Audio", decoded.suggestedTitle)
        assertEquals("gemini-flash-lite-latest", decoded.modelUsed)
        assertNotNull(decoded.quota)
        assertEquals(SubscriptionTier.STUDIO, decoded.quota?.tier)
        assertEquals(12, decoded.quota?.used)
        assertEquals(188, decoded.quota?.remaining)
    }

    @Test
    fun managedAiProxyCodec_decodesQuotaExceededAndHttpErrors() {
        val quotaBody = """
            {
              "code": "QUOTA_EXCEEDED",
              "message": "All 5 free trial scripts used.",
              "quota": {
                "tier": "FREE",
                "used": 5,
                "limit": 5,
                "remaining": 0
              }
            }
        """.trimIndent()

        val quotaErr = ManagedAiProxyCodec.decodeErrorResponse(402, quotaBody)
        assertTrue(quotaErr is ManagedAiQuotaExceededException)
        val typed = quotaErr as ManagedAiQuotaExceededException
        assertEquals(5, typed.quota?.used)
        assertEquals(0, typed.quota?.remaining)

        val authErr = ManagedAiProxyCodec.decodeErrorResponse(
            401,
            """{"code":"APP_CHECK_INVALID","message":"Bad App Check token"}""",
        )
        assertTrue(authErr is ManagedAiHttpException)
        assertEquals(401, (authErr as ManagedAiHttpException).statusCode)
        assertEquals("APP_CHECK_INVALID", authErr.errorCode)
    }

    @Test
    fun aiScriptService_autoModeRoutesToManagedCloudAndSyncsQuota() = runTest {
        val syncedQuotas = mutableListOf<AiQuotaSnapshot>()
        val fakeTransport = object : ManagedAiTransport {
            override suspend fun generateScript(
                endpointUrl: String,
                request: AiScriptRequest,
                entitlement: UserEntitlement,
            ): Result<ManagedAiProxyResponse> {
                return Result.success(
                    ManagedAiProxyResponse(
                        vpmlScript = """
                            ---
                            title: Studio Script
                            camera: front
                            ---
                            <shot id="1" title="Hook" zoom="1.0x">
                              Ready to film without fiddling with API keys?
                            </shot>
                        """.trimIndent(),
                        suggestedTitle = "Studio Script",
                        modelUsed = "gemini-flash-lite-latest",
                        quota = AiQuotaSnapshot(
                            tier = SubscriptionTier.FREE,
                            used = 1,
                            limit = 5,
                            isServerSynced = true,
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
                action = AiScriptAction.GENERATE_FROM_IDEA,
                topicOrTitle = "Zero-Key AI Scripting",
            ),
            settings = TeleprompterSettings(
                aiEngineMode = TeleprompterSettings.AI_ENGINE_AUTO,
                geminiApiKey = "",
            ),
            entitlement = UserEntitlement(
                tier = SubscriptionTier.FREE,
                quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 0, limit = 5),
            ),
            onQuotaUpdated = { syncedQuotas.add(it) },
        ).getOrThrow()

        assertEquals(AiEngineUsed.MANAGED_CLOUD, result.engineUsed)
        assertEquals("Studio Script", result.suggestedTitle)
        assertEquals(1, syncedQuotas.size)
        assertEquals(4, syncedQuotas.first().remaining)
    }

    @Test
    fun aiScriptService_managedModePropagatesQuotaExceeded() = runTest {
        val syncedQuotas = mutableListOf<AiQuotaSnapshot>()
        val fakeTransport = object : ManagedAiTransport {
            override suspend fun generateScript(
                endpointUrl: String,
                request: AiScriptRequest,
                entitlement: UserEntitlement,
            ): Result<ManagedAiProxyResponse> {
                return Result.failure(
                    ManagedAiQuotaExceededException(
                        quota = AiQuotaSnapshot(
                            tier = SubscriptionTier.FREE,
                            used = 5,
                            limit = 5,
                            isServerSynced = true,
                        ),
                        message = "Free trial exhausted",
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
                action = AiScriptAction.GENERATE_FROM_IDEA,
                topicOrTitle = "Quota Test",
            ),
            settings = TeleprompterSettings(
                aiEngineMode = TeleprompterSettings.AI_ENGINE_MANAGED_CLOUD,
            ),
            entitlement = UserEntitlement(),
            onQuotaUpdated = { syncedQuotas.add(it) },
        )

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ManagedAiQuotaExceededException)
        assertEquals(1, syncedQuotas.size)
        assertTrue(syncedQuotas.first().isExhausted)
    }
}
