package com.uppergrades.videoprodpro.domain

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.billing.AiQuotaSnapshot
import com.uppergrades.videoprodpro.billing.BillingCatalog
import com.uppergrades.videoprodpro.billing.SubscriptionTier
import com.uppergrades.videoprodpro.billing.UserEntitlement
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class ManagedAiAuthTokens(
    val idToken: String? = null,
    val appCheckToken: String? = null,
    val firebaseUid: String? = null,
    val isFirebaseConfigured: Boolean = false,
)

interface ManagedAiAuthProvider {
    suspend fun getAuthTokens(): ManagedAiAuthTokens
}

/**
 * Provides Firebase Auth (anonymous sign-in) + Firebase App Check (Play Integrity) tokens
 * when `app/google-services.json` is present. Gracefully returns an unconfigured marker
 * before Firebase is initialized so local/BYOK builds never crash.
 */
class FirebaseManagedAiAuthProvider(
    context: Context,
) : ManagedAiAuthProvider {

    private val appContext = context.applicationContext

    @Volatile
    private var appCheckInstalled = false

    override suspend fun getAuthTokens(): ManagedAiAuthTokens {
        val apps = runCatching { FirebaseApp.getApps(appContext) }.getOrDefault(emptyList())
        if (apps.isEmpty()) {
            return ManagedAiAuthTokens(isFirebaseConfigured = false)
        }

        if (!appCheckInstalled) {
            runCatching {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProviderFactory())
                appCheckInstalled = true
            }.onFailure { err ->
                Log.w(TAG, "App Check provider install skipped: ${err.localizedMessage}")
            }
        }

        val auth = FirebaseAuth.getInstance()
        val user = auth.currentUser ?: runCatching {
            auth.signInAnonymously().await().user
        }.onFailure { err ->
            Log.w(TAG, "Anonymous Firebase sign-in failed: ${err.localizedMessage}")
        }.getOrNull()

        val idToken = user?.let {
            runCatching { it.getIdToken(false).await().token }.getOrNull()
        }

        val appCheckToken = runCatching {
            FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
        }.onFailure { err ->
            Log.w(TAG, "App Check token fetch failed: ${err.localizedMessage}")
        }.getOrNull()

        return ManagedAiAuthTokens(
            idToken = idToken,
            appCheckToken = appCheckToken,
            firebaseUid = user?.uid,
            isFirebaseConfigured = true,
        )
    }

    /**
     * Play Integrity for real (Play-installed) builds. Debug builds are sideloaded, which Play
     * Integrity rejects, so they use the debug provider: it logs a token
     * ("Enter this debug secret into the allow list…") to add under Firebase console →
     * App Check → Apps → Manage debug tokens.
     */
    private fun appCheckProviderFactory(): com.google.firebase.appcheck.AppCheckProviderFactory {
        if (BuildConfig.DEBUG) {
            runCatching {
                val cls = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                return cls.getMethod("getInstance").invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
            }.onFailure { Log.w(TAG, "Debug App Check provider unavailable: ${it.localizedMessage}") }
        }
        return PlayIntegrityAppCheckProviderFactory.getInstance()
    }

    companion object {
        private const val TAG = "FirebaseManagedAiAuth"
    }
}

class ManagedAiQuotaExceededException(
    val quota: AiQuotaSnapshot?,
    override val message: String,
) : Exception(message)

class ManagedAiHttpException(
    val statusCode: Int,
    val errorCode: String?,
    override val message: String,
) : Exception(message)

data class ManagedAiProxyResponse(
    val vpmlScript: String,
    val suggestedTitle: String,
    val hooks: List<HookVariation> = emptyList(),
    val modelUsed: String? = null,
    val quota: AiQuotaSnapshot? = null,
    val shotEditAllowance: com.uppergrades.videoprodpro.billing.ShotEditAllowance? = null,
)

/**
 * Encodes and decodes JSON payloads exchanged with the VideoProdPro Managed AI
 * Cloud Function (`/generateScript`).
 */
object ManagedAiProxyCodec {

    private val json = Json { ignoreUnknownKeys = true }

    fun encodeRequest(
        request: AiScriptRequest,
        entitlement: UserEntitlement,
    ): String {
        return buildJsonObject {
            put("action", request.action.name)
            put("topicOrTitle", request.topicOrTitle)
            put("notesOrScript", request.notesOrScript)
            put("targetDurationSec", request.targetDurationSec)
            put("tone", request.tone.name)
            put("targetWpm", request.targetWpm)
            put("targetSecondsPerCut", request.targetSecondsPerCut.toDouble())
            if (request.editInstruction.isNotBlank()) {
                put("editInstruction", request.editInstruction.trim())
            }
            if (request.targetShotIds.isNotEmpty()) {
                put(
                    "targetShotIds",
                    kotlinx.serialization.json.buildJsonArray {
                        request.targetShotIds.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                    },
                )
            }
            request.sceneQuotaKey?.takeIf { it.isNotBlank() }?.let { put("sceneQuotaKey", it) }
            request.voiceName?.trim()?.takeIf { it.isNotBlank() }?.let { put("voiceName", it.take(60)) }
            request.voiceInstructions?.trim()?.takeIf { it.isNotBlank() }?.let {
                put("voiceInstructions", it.take(600))
            }
            put("installId", entitlement.installId)
            entitlement.deviceHash.takeIf { it.isNotBlank() }?.let { put("deviceHash", it) }
            entitlement.activeProductId?.let { put("productId", it) }
            entitlement.activePurchaseToken?.let { put("purchaseToken", it) }
        }.toString()
    }

    fun decodeSuccessResponse(
        body: String,
        fallbackTitle: String,
    ): Result<ManagedAiProxyResponse> = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val vpmlScript = root["vpmlScript"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val suggestedTitle = root["suggestedTitle"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: fallbackTitle
        val modelUsed = root["modelUsed"]?.jsonPrimitive?.contentOrNull
        val hooks = root["hooks"]?.let { el ->
            runCatching {
                el.jsonArray.mapNotNull { item ->
                    val obj = item.jsonObject
                    val style = obj["style"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val text = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (style.isNotBlank() && text.isNotBlank()) HookVariation(style, text) else null
                }
            }.getOrDefault(emptyList())
        }.orEmpty()
        val quota = root["quota"]?.let { runCatching { parseQuotaObject(it.jsonObject) }.getOrNull() }
        val shotEditAllowance = root["shotEditAllowance"]?.let {
            runCatching { parseShotEditAllowance(it.jsonObject) }.getOrNull()
        }

        if (vpmlScript.isBlank() && hooks.isEmpty()) {
            error("Managed AI proxy returned an empty script payload")
        }

        ManagedAiProxyResponse(
            vpmlScript = vpmlScript,
            suggestedTitle = suggestedTitle,
            hooks = hooks,
            modelUsed = modelUsed,
            quota = quota,
            shotEditAllowance = shotEditAllowance,
        )
    }

    fun decodeErrorResponse(
        statusCode: Int,
        body: String,
    ): Exception {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        val errorObj = root?.get("error")?.let { runCatching { it.jsonObject }.getOrNull() } ?: root
        val code = errorObj?.get("code")?.jsonPrimitive?.contentOrNull
            ?: root?.get("code")?.jsonPrimitive?.contentOrNull
        val message = errorObj?.get("message")?.jsonPrimitive?.contentOrNull
            ?: root?.get("message")?.jsonPrimitive?.contentOrNull
            ?: "Managed Cloud AI request failed (HTTP $statusCode)"
        val quota = root?.get("quota")?.let { runCatching { parseQuotaObject(it.jsonObject) }.getOrNull() }

        return if (statusCode == 402 || code == "QUOTA_EXCEEDED") {
            ManagedAiQuotaExceededException(quota = quota, message = message)
        } else {
            ManagedAiHttpException(statusCode = statusCode, errorCode = code, message = message)
        }
    }

    private fun parseQuotaObject(obj: JsonObject): AiQuotaSnapshot {
        val tierRaw = obj["tier"]?.jsonPrimitive?.contentOrNull.orEmpty().uppercase()
        val tier = runCatching { SubscriptionTier.valueOf(tierRaw) }.getOrDefault(SubscriptionTier.FREE)
        val defaultLimit = if (tier == SubscriptionTier.STUDIO) {
            BillingCatalog.STUDIO_MONTHLY_SCRIPT_LIMIT
        } else {
            BillingCatalog.FREE_TRIAL_SCRIPT_LIMIT
        }
        val used = (obj["used"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0)
        val trialRunsUsed = (obj["trialRunsUsed"]?.jsonPrimitive?.intOrNull
            ?: if (tier == SubscriptionTier.STUDIO) 0 else used).coerceAtLeast(0)
        val consumedTrialRun =
            obj["consumedTrialRun"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() == true
        val trialRunNumber = obj["trialRunNumber"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
        return AiQuotaSnapshot(
            tier = tier,
            used = used,
            limit = (obj["limit"]?.jsonPrimitive?.intOrNull ?: defaultLimit).coerceAtLeast(1),
            resetAtEpochMs = obj["resetAtEpochMs"]?.jsonPrimitive?.longOrNull,
            isServerSynced = true,
            trialRunsUsed = trialRunsUsed,
            consumedTrialRun = consumedTrialRun,
            trialRunNumber = trialRunNumber,
        )
    }

    private fun parseShotEditAllowance(obj: JsonObject): com.uppergrades.videoprodpro.billing.ShotEditAllowance {
        val freeLimit = (obj["freeLimit"]?.jsonPrimitive?.intOrNull ?: BillingCatalog.FREE_SHOT_EDITS_PER_SCENE)
            .coerceAtLeast(0)
        val paidBundleSize = (obj["paidBundleSize"]?.jsonPrimitive?.intOrNull ?: BillingCatalog.PAID_SHOT_EDITS_PER_CREDIT)
            .coerceAtLeast(1)
        return com.uppergrades.videoprodpro.billing.ShotEditAllowance(
            sceneKey = obj["sceneKey"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            used = (obj["used"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
            freeLimit = freeLimit,
            freeRemaining = (obj["freeRemaining"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
            paidBundleSize = paidBundleSize,
            paidBundleRemaining = (obj["paidBundleRemaining"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
            chargedCreditThisRequest = obj["chargedCreditThisRequest"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() == true,
        )
    }
}

interface ManagedAiTransport {
    suspend fun generateScript(
        endpointUrl: String,
        request: AiScriptRequest,
        entitlement: UserEntitlement,
    ): Result<ManagedAiProxyResponse>
}

class HttpManagedAiTransport(
    private val authProvider: ManagedAiAuthProvider,
) : ManagedAiTransport {

    override suspend fun generateScript(
        endpointUrl: String,
        request: AiScriptRequest,
        entitlement: UserEntitlement,
    ): Result<ManagedAiProxyResponse> = runCatching {
        val trimmedUrl = endpointUrl.trim()
        require(trimmedUrl.startsWith("https://") || trimmedUrl.startsWith("http://10.0.2.2") || trimmedUrl.startsWith("http://127.0.0.1")) {
            "Managed Cloud AI endpoint must use HTTPS."
        }

        val tokens = authProvider.getAuthTokens()
        val payload = ManagedAiProxyCodec.encodeRequest(request, entitlement)

        val connection = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            tokens.idToken?.takeIf { it.isNotBlank() }?.let {
                setRequestProperty("Authorization", "Bearer $it")
            }
            tokens.appCheckToken?.takeIf { it.isNotBlank() }?.let {
                setRequestProperty("X-Firebase-AppCheck", it)
            }
        }

        try {
            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload)
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            if (code !in 200..299) {
                throw ManagedAiProxyCodec.decodeErrorResponse(code, body)
            }
            ManagedAiProxyCodec.decodeSuccessResponse(
                body = body,
                fallbackTitle = request.topicOrTitle.trim().ifBlank { "AI Script" },
            ).getOrThrow()
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        fun resolveEndpointUrl(overrideUrl: String): String {
            return overrideUrl.trim().ifBlank { BuildConfig.MANAGED_AI_ENDPOINT_URL.trim() }
        }
    }
}
