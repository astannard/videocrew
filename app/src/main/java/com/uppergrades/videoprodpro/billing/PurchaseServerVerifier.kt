package com.uppergrades.videoprodpro.billing

import android.util.Log
import com.uppergrades.videoprodpro.domain.ManagedAiAuthProvider
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** What the server said about a review code. */
sealed interface ReviewCodeResult {
    data class Granted(val untilEpochMs: Long) : ReviewCodeResult
    data object WrongCode : ReviewCodeResult
    data object Unavailable : ReviewCodeResult
}

/** Tells the backend about a Google Play purchase so it can verify and record it. */
interface PurchaseServerVerifier {
    /** Firebase uid to attach to purchases as Play's obfuscated account id, or null. */
    suspend fun accountId(): String?

    /** Returns true when the server verified the purchase. */
    suspend fun verify(purchaseToken: String, productId: String?): Boolean

    /** Checks the code app-store reviewers use to open Pro without paying. */
    suspend fun redeemReviewCode(code: String): ReviewCodeResult = ReviewCodeResult.Unavailable
}

/**
 * Calls the `verifyPlaySubscription` Cloud Function, which sits next to `generateScript`.
 */
class HttpPurchaseServerVerifier(
    private val authProvider: ManagedAiAuthProvider,
    private val generateScriptUrl: suspend () -> String,
) : PurchaseServerVerifier {

    override suspend fun accountId(): String? =
        runCatching { authProvider.getAuthTokens().firebaseUid }.getOrNull()

    override suspend fun verify(purchaseToken: String, productId: String?): Boolean =
        withContext(Dispatchers.IO) {
            val url = verifyUrlFor(generateScriptUrl()) ?: return@withContext false
            val tokens = authProvider.getAuthTokens()
            if (tokens.idToken.isNullOrBlank()) return@withContext false
            val payload = buildJsonObject {
                put("purchaseToken", purchaseToken)
                productId?.let { put("productId", it) }
            }.toString()
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer ${tokens.idToken}")
                    tokens.appCheckToken?.takeIf { it.isNotBlank() }?.let {
                        setRequestProperty("X-Firebase-AppCheck", it)
                    }
                }
                try {
                    OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { it.write(payload) }
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        Log.w(TAG, "Purchase verification HTTP $code: ${body.take(200)}")
                    }
                    code in 200..299
                } finally {
                    conn.disconnect()
                }
            }.onFailure { Log.w(TAG, "Purchase verification failed: ${it.localizedMessage}") }
                .getOrDefault(false)
        }

    override suspend fun redeemReviewCode(code: String): ReviewCodeResult =
        withContext(Dispatchers.IO) {
            runCatching<ReviewCodeResult> {
                val url = functionUrlFor(generateScriptUrl(), "redeemReviewCode")
                    ?: return@runCatching ReviewCodeResult.Unavailable
                val tokens = authProvider.getAuthTokens()
                if (tokens.idToken.isNullOrBlank()) return@runCatching ReviewCodeResult.Unavailable
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer ${tokens.idToken}")
                }
                try {
                    val payload = buildJsonObject { put("code", code) }.toString()
                    OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { it.write(payload) }
                    when (val status = conn.responseCode) {
                        in 200..299 -> {
                            val body = conn.inputStream.bufferedReader().use { it.readText() }
                            val until = Json.parseToJsonElement(body).jsonObject["expiresAtEpochMs"]
                                ?.jsonPrimitive?.longOrNull
                            if (until != null) ReviewCodeResult.Granted(until) else ReviewCodeResult.Unavailable
                        }
                        403 -> ReviewCodeResult.WrongCode
                        else -> {
                            Log.w(TAG, "Review code check HTTP $status")
                            ReviewCodeResult.Unavailable
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }.onFailure { Log.w(TAG, "Review code check failed: ${it.localizedMessage}") }
                .getOrDefault(ReviewCodeResult.Unavailable)
        }

    companion object {
        private const val TAG = "PurchaseServerVerifier"

        /** `https://…/generateScript` → `https://…/verifyPlaySubscription`. */
        fun verifyUrlFor(generateScriptUrl: String): String? =
            functionUrlFor(generateScriptUrl, "verifyPlaySubscription")

        /** Address of another Cloud Function deployed next to `generateScript`. */
        fun functionUrlFor(generateScriptUrl: String, functionName: String): String? {
            val trimmed = generateScriptUrl.trim().trimEnd('/')
            if (!trimmed.startsWith("https://")) return null
            val base = trimmed.substringBeforeLast('/', missingDelimiterValue = "")
            if (base.length <= "https://".length) return null
            return "$base/$functionName"
        }
    }
}
