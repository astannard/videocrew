package com.uppergrades.videoprodpro.domain

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult
    data class NeedsUserConsent(val intentSender: IntentSender) : DriveAuthResult
    data class Error(
        val message: String,
        val isConfigurationIssue: Boolean = false,
    ) : DriveAuthResult
}

interface GoogleDriveAuthProvider {
    suspend fun requestAuthorization(): DriveAuthResult
    fun parseConsentResult(resultCode: Int, data: Intent?): DriveAuthResult
    suspend fun clearCachedToken(accessToken: String)
}

/**
 * Acquires read-only Google Drive OAuth 2.0 access tokens using Google Play Services
 * [Identity.getAuthorizationClient] (`drive.readonly` scope).
 */
class PlayServicesGoogleDriveAuthManager(
    context: Context,
) : GoogleDriveAuthProvider {

    private val appContext = context.applicationContext
    private val driveReadOnlyScope = Scope(DRIVE_READONLY_SCOPE)

    override suspend fun requestAuthorization(): DriveAuthResult {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveReadOnlyScope))
            .build()

        return try {
            val result = Identity.getAuthorizationClient(appContext)
                .authorize(request)
                .await()

            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    DriveAuthResult.NeedsUserConsent(pendingIntent.intentSender)
                } else {
                    DriveAuthResult.Error("Google Drive sign-in requires permission, but no consent dialog was returned.")
                }
            } else {
                val token = result.accessToken?.trim().orEmpty()
                if (token.isNotBlank()) {
                    DriveAuthResult.Authorized(token)
                } else {
                    DriveAuthResult.Error("Google Drive did not return an access token. Please try connecting again.")
                }
            }
        } catch (err: ApiException) {
            mapApiException(err)
        } catch (err: Exception) {
            DriveAuthResult.Error(
                message = err.localizedMessage ?: "Unable to connect to Google Drive.",
            )
        }
    }

    override fun parseConsentResult(resultCode: Int, data: Intent?): DriveAuthResult {
        if (resultCode != Activity.RESULT_OK || data == null) {
            return DriveAuthResult.Error("Google Drive sign-in was cancelled.")
        }
        return try {
            val authResult = Identity.getAuthorizationClient(appContext)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken?.trim().orEmpty()
            if (token.isNotBlank()) {
                DriveAuthResult.Authorized(token)
            } else {
                DriveAuthResult.Error("Google Drive permission was granted, but no access token was returned.")
            }
        } catch (err: ApiException) {
            mapApiException(err)
        } catch (err: Exception) {
            DriveAuthResult.Error(
                message = err.localizedMessage ?: "Failed to finish Google Drive sign-in.",
            )
        }
    }

    override suspend fun clearCachedToken(accessToken: String) {
        if (accessToken.isBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                GoogleAuthUtil.clearToken(appContext, accessToken)
            }
        }
    }

    private fun mapApiException(err: ApiException): DriveAuthResult.Error {
        return when (err.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR -> DriveAuthResult.Error(
                message = "Google Drive OAuth is not configured for this build yet. " +
                    "Enable the Google Drive API and register an Android OAuth Client ID " +
                    "for com.uppergrades.videocrew (with your signing SHA-1) in Google Cloud Console.",
                isConfigurationIssue = true,
            )
            CommonStatusCodes.NETWORK_ERROR -> DriveAuthResult.Error(
                message = "No network connection. Check your internet connection and try again.",
            )
            CommonStatusCodes.CANCELED -> DriveAuthResult.Error(
                message = "Google Drive sign-in was cancelled.",
            )
            CommonStatusCodes.SIGN_IN_REQUIRED -> DriveAuthResult.Error(
                message = "Please sign in to a Google account on this device and try again.",
            )
            else -> DriveAuthResult.Error(
                message = "Google Drive authorization failed (code ${err.statusCode}): " +
                    (err.localizedMessage ?: "Unknown error"),
                isConfigurationIssue = err.statusCode == 10 || err.statusCode == 16,
            )
        }
    }

    companion object {
        const val DRIVE_READONLY_SCOPE = "https://www.googleapis.com/auth/drive.readonly"
    }
}
