package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

private suspend fun signInWithFirebase(token: String) {
    require(token.isNotBlank()) { "Google Sign-In returned an empty ID token." }
    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
}

private fun isSystemAuthFailure(message: String?): Boolean {
    if (message.isNullOrBlank()) return false
    val lower = message.lowercase()
    return lower.contains("28444") ||
        lower.contains("developer console") ||
        lower.contains("developer_error") ||
        lower.contains("reauth") ||
        lower.contains("16:") ||
        lower.contains("10:") ||
        lower.contains("7:") ||
        lower.contains("12500") ||
        lower.contains("12502") ||
        lower.contains("sha") ||
        lower.contains("not configured") ||
        lower.contains("misconfigured") ||
        lower.contains("cannot find") ||
        lower.contains("matching credential") ||
        lower.contains("failed") ||
        lower.contains("error") ||
        lower.contains("invalid") ||
        lower.contains("timeout") ||
        lower.contains("network") ||
        lower.contains("play services")
}

private fun formatCancellationMessage(e: GetCredentialCancellationException): String {
    val raw = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message.orEmpty()
    return if (isSystemAuthFailure(raw)) {
        "Google Sign-In failed ($raw). Uninstall the old app and install the latest APK built with the project's registered SHA-1."
    } else if (raw.isNotBlank()) {
        "Sign-in did not complete ($raw). Tap Sign in with Google to try again."
    } else {
        "Sign-in did not complete. Check your internet connection, Google Play Services, and try again."
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, primaryRequest).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                signInWithFirebase(token)
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received from Google Sign-In: ${cred.type}")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled/rejected: type=${e.type}, msg=${e.message}", e)
            // On Credential Manager 1.5+, SHA-1 mismatches can surface as generic cancellation;
            // always show a concise message so users aren't stuck wondering why nothing happened.
            onAuthError(formatCancellationMessage(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            Log.w("Auth", "Primary Google Sign-In failed (${e::class.simpleName}): ${e.message}", e)
            // Fallback request for Android 12 devices / older Play Services where GetSignInWithGoogleOption fails
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            try {
                val cred = credentialManager.getCredential(activity, fallbackRequest).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    signInWithFirebase(token)
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type received from Google Sign-In: ${cred.type}")
                }
            } catch (fe: GetCredentialCancellationException) {
                Log.w("Auth", "Fallback Google Sign-In cancelled/rejected: type=${fe.type}, msg=${fe.message}", fe)
                onAuthError(formatCancellationMessage(fe))
            } catch (fe: CancellationException) {
                throw fe
            } catch (fe: NoCredentialException) {
                onAuthError("No Google account found on this device. Add a Google account in Settings and try again.")
            } catch (fe: GetCredentialUnsupportedException) {
                onAuthError("Google Sign-In requires updated Google Play Services on this device.")
            } catch (fe: Exception) {
                Log.e("Auth", "Fallback Google Sign-In failed", fe)
                onAuthError(fe.localizedMessage ?: e.localizedMessage ?: "Sign in failed. Please check your internet and Google Play Services.")
            }
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In / Firebase auth failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please check your internet connection and try again.")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
