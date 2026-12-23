package com.uppergrades.videoprodpro.billing

import android.util.Log
import com.uppergrades.videoprodpro.domain.ManagedAiAuthProvider
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Tells the backend about a Google Play purchase so it can verify and record it. */
interface PurchaseServerVerifier {
    /** Firebase uid to attach to purchases as Play's obfuscated account id, or null. */
    suspend fun accountId(): String?

    /** Returns true when the server verified the purchase. */
    suspend fun verify(purchaseToken: String, productId: String?): Boolean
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

    companion object {
        private const val TAG = "PurchaseServerVerifier"

        /** `https://…/generateScript` → `https://…/verifyPlaySubscription`. */
        fun verifyUrlFor(generateScriptUrl: String): String? {
            val trimmed = generateScriptUrl.trim().trimEnd('/')
            if (!trimmed.startsWith("https://")) return null
            val base = trimmed.substringBeforeLast('/', missingDelimiterValue = "")
            if (base.length <= "https://".length) return null
            return "$base/verifyPlaySubscription"
        }
    }
}
