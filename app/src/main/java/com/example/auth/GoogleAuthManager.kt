package com.example.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GoogleAuthUiState(
    val isAuthenticated: Boolean = false,
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val accountLabel: String
        get() = email.ifBlank { displayName.ifBlank { "Google Account" } }
}

/**
 * 100% Free Firebase Google Sign-In using Jetpack Credential Manager.
 * Works on Firebase Spark (no-cost) plan with zero SMS fees or Blaze billing required.
 */
class GoogleAuthManager {

    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<GoogleAuthUiState> = _state.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user != null) {
            _state.value = _state.value.copy(
                isAuthenticated = true,
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                isLoading = false,
                errorMessage = null,
            )
        } else {
            _state.value = _state.value.copy(
                isAuthenticated = false,
                uid = "",
                email = "",
                displayName = "",
            )
        }
    }

    init {
        runCatching { auth.addAuthStateListener(authStateListener) }
    }

    private fun buildInitialState(): GoogleAuthUiState {
        val current = runCatching { auth.currentUser }.getOrNull()
        return if (current != null) {
            GoogleAuthUiState(
                isAuthenticated = true,
                uid = current.uid,
                email = current.email.orEmpty(),
                displayName = current.displayName.orEmpty(),
            )
        } else {
            GoogleAuthUiState()
        }
    }

    /**
     * Silent auto sign-in on startup for returning users who already authorized this app.
     * Falls back cleanly to the visible "Continue with Google" button if no saved credential exists.
     */
    fun attemptAutoSignIn(context: Context) {
        if (runCatching { auth.currentUser }.getOrNull() != null) return
        val activity = context.findActivity() ?: return
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return
        }
        val credentialManager = CredentialManager.create(activity)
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
                val credential = credentialManager.getCredential(activity, request).credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    completeFirebaseSignIn(token, silent = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Silent Google auto sign-in unavailable: ${e.message}")
            }
        }
    }

    /**
     * Interactive Google Sign-In triggered by tapping "Continue with Google".
     * Uses a single GetSignInWithGoogleOption per request as recommended by Android Credential Manager.
     */
    fun signInWithGoogle(context: Context) {
        val activity = context.findActivity()
        if (activity == null) {
            _state.value = _state.value.copy(
                isLoading = false,
                errorMessage = "Unable to open Google Sign-In window. Please restart the app and try again.",
            )
            return
        }

        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "default_web_client_id missing", e)
            _state.value = _state.value.copy(
                isLoading = false,
                errorMessage = "Google Sign-In config is missing. Ensure app/google-services.json is included in the build.",
            )
            return
        }

        _state.value = _state.value.copy(
            isLoading = true,
            statusMessage = null,
            errorMessage = null,
        )

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val credential = credentialManager.getCredential(activity, request).credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    completeFirebaseSignIn(idToken, silent = false)
                } else {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = "Unexpected sign-in response. Please try again.",
                    )
                }
            } catch (e: GetCredentialCancellationException) {
                val raw = e.message.orEmpty()
                Log.w(TAG, "Google Sign-In cancelled or dismissed: $raw", e)
                val isConfigOrAuthError = raw.contains("28444", ignoreCase = true) ||
                    raw.contains("developer", ignoreCase = true) ||
                    raw.contains("reauth", ignoreCase = true) ||
                    raw.contains("16", ignoreCase = true)
                _state.value = _state.value.copy(
                    isLoading = false,
                    statusMessage = null,
                    errorMessage = if (isConfigOrAuthError) {
                        "Google Sign-In setup error ($raw). Add this Release APK's SHA-1 fingerprint in Firebase Console → Project Settings."
                    } else {
                        null
                    },
                )
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No Google account available", e)
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "No Google account found on this device. Add a Google account in Settings and retry.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = friendlyCredentialError(e),
                )
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "Google Sign-In failed. Please check internet and retry.",
                )
            }
        }
    }

    private fun completeFirebaseSignIn(idToken: String, silent: Boolean) {
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(firebaseCred)
            .addOnSuccessListener { result ->
                val user = result.user
                _state.value = _state.value.copy(
                    isAuthenticated = true,
                    uid = user?.uid.orEmpty(),
                    email = user?.email.orEmpty(),
                    displayName = user?.displayName.orEmpty(),
                    isLoading = false,
                    statusMessage = "Signed in!",
                    errorMessage = null,
                )
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Firebase signInWithCredential failed", e)
                if (!silent) {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Could not complete Google Sign-In. Please retry.",
                    )
                }
            }
    }

    fun signOut(context: Context, onComplete: () -> Unit = {}) {
        val credentialManager = CredentialManager.create(context.applicationContext ?: context)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    runCatching { auth.signOut() }
                    _state.value = GoogleAuthUiState()
                    onComplete()
                }
            }
        }
    }

    fun clearTransientMessage() {
        _state.value = _state.value.copy(errorMessage = null, statusMessage = null)
    }

    fun dispose() {
        runCatching { auth.removeAuthStateListener(authStateListener) }
        scope.cancel()
    }

    private fun friendlyCredentialError(e: GetCredentialException): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("10", ignoreCase = true) || msg.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                "Google Sign-In SHA-1/SHA-256 mismatch in Firebase Console. Verify this APK's fingerprint is registered."
            msg.contains("network", ignoreCase = true) ->
                "Internet connection required for Google Sign-In. Please check your network and retry."
            else -> msg.ifBlank { "Google Sign-In failed. Please retry." }
        }
    }

    companion object {
        private const val TAG = "ProfNeetGoogleAuth"
    }
}
