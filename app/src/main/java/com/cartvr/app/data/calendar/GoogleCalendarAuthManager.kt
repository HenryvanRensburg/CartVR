package com.cartvr.app.data.calendar

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface GoogleAuthOutcome {
    data class Authorized(val accessToken: String) : GoogleAuthOutcome
    data class NeedsConsent(val pendingIntent: PendingIntent) : GoogleAuthOutcome
    data class Failed(val message: String) : GoogleAuthOutcome
}

class GoogleCalendarAuthManager {

    companion object {
        const val CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar"
    }

    suspend fun authorize(context: Context): GoogleAuthOutcome {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(CALENDAR_SCOPE)))
                .build()

            val result = Identity.getAuthorizationClient(context)
                .authorize(request)
                .awaitTask()

            val pendingIntent = result.pendingIntent
            val token = result.accessToken
            when {
                result.hasResolution() && pendingIntent != null -> {
                    GoogleAuthOutcome.NeedsConsent(pendingIntent)
                }
                !token.isNullOrBlank() -> {
                    GoogleAuthOutcome.Authorized(token)
                }
                else -> {
                    GoogleAuthOutcome.Failed("Google did not return an access token. Please try connecting again.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (err: Throwable) {
            GoogleAuthOutcome.Failed(formatAuthError(err))
        }
    }

    fun extractTokenFromActivityResult(context: Context, data: Intent?): Result<String> {
        if (data == null) {
            return Result.failure(IllegalStateException("Google Calendar sign-in was cancelled."))
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Google did not return Calendar access permission."))
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (err: Throwable) {
            Result.failure(IllegalStateException(formatAuthError(err), err))
        }
    }

    suspend fun clearCachedToken(context: Context, accessToken: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                GoogleAuthUtil.clearToken(context, accessToken)
            }
        }
    }

    private fun formatAuthError(err: Throwable): String {
        val api = err as? ApiException
        return when (api?.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR ->
                "Google OAuth isn't configured for this app yet (DEVELOPER_ERROR). Check your Android OAuth Client ID and SHA-1 fingerprint in Google Cloud Console."
            CommonStatusCodes.CANCELED ->
                "Google Calendar connection was cancelled."
            CommonStatusCodes.NETWORK_ERROR ->
                "Network error contacting Google. Please check your connection and try again."
            CommonStatusCodes.SIGN_IN_REQUIRED ->
                "Please sign in to your Google account on this phone and try again."
            12501 ->
                "Google Calendar permission was cancelled."
            else ->
                err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not connect to Google Calendar."
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
