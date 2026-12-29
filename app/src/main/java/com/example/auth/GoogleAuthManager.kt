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
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit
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
    val phoneNumber: String = "",
    val isPhoneVerified: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val otpVerificationId: String? = null,
    val otpSending: Boolean = false,
    val otpVerifying: Boolean = false,
    val otpInfoMessage: String? = null,
    val otpErrorMessage: String? = null,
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

    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user != null) {
            val verifiedPhone = user.phoneNumber.orEmpty()
            _state.value = _state.value.copy(
                isAuthenticated = true,
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                phoneNumber = verifiedPhone,
                isPhoneVerified = verifiedPhone.isNotBlank(),
                isLoading = false,
                errorMessage = null,
            )
        } else {
            _state.value = _state.value.copy(
                isAuthenticated = false,
                uid = "",
                email = "",
                displayName = "",
                phoneNumber = "",
                isPhoneVerified = false,
                otpVerificationId = null,
            )
        }
    }

    init {
        runCatching { auth.addAuthStateListener(authStateListener) }
    }

    private fun buildInitialState(): GoogleAuthUiState {
        val current = runCatching { auth.currentUser }.getOrNull()
        return if (current != null) {
            val verifiedPhone = current.phoneNumber.orEmpty()
            GoogleAuthUiState(
                isAuthenticated = true,
                uid = current.uid,
                email = current.email.orEmpty(),
                displayName = current.displayName.orEmpty(),
                phoneNumber = verifiedPhone,
                isPhoneVerified = verifiedPhone.isNotBlank(),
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

    fun clearOtpMessages() {
        _state.value = _state.value.copy(otpErrorMessage = null, otpInfoMessage = null)
    }

    fun sendPhoneOtp(context: Context, phoneDigits: String, forceResend: Boolean = false) {
        val activity = context.findActivity()
        val clean = phoneDigits.filter { it.isDigit() }.removePrefix("91").takeLast(10)
        if (!Regex("^[6-9]\\d{9}$").matches(clean)) {
            _state.value = _state.value.copy(
                otpSending = false,
                otpErrorMessage = "Enter a valid 10-digit Indian mobile number.",
            )
            return
        }
        if (activity == null) {
            _state.value = _state.value.copy(
                otpSending = false,
                otpErrorMessage = "Unable to start SMS OTP check. Please restart the app and retry.",
            )
            return
        }

        val e164 = "+91$clean"
        _state.value = _state.value.copy(
            otpSending = true,
            otpErrorMessage = null,
            otpInfoMessage = "Sending real SMS OTP to $e164...",
        )

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                linkPhoneCredential(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                val raw = e.localizedMessage ?: e.message.orEmpty()
                val friendly = when {
                    raw.contains("billing", ignoreCase = true) || raw.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
                        "Real SMS OTP requires Firebase Blaze plan enabled in Firebase Console."
                    raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) || raw.contains("disabled", ignoreCase = true) ->
                        "Phone Sign-In is disabled in Firebase Console → Authentication → Sign-in method → Phone."
                    raw.contains("too many requests", ignoreCase = true) || raw.contains("QUOTA", ignoreCase = true) ->
                        "Too many OTP attempts right now. Wait a few minutes and retry."
                    else -> raw.ifBlank { "Could not send SMS OTP. Check Firebase Phone Auth setup." }
                }
                _state.value = _state.value.copy(
                    otpSending = false,
                    otpVerifying = false,
                    otpInfoMessage = null,
                    otpErrorMessage = friendly,
                )
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken,
            ) {
                resendToken = token
                _state.value = _state.value.copy(
                    otpSending = false,
                    otpVerificationId = verificationId,
                    otpErrorMessage = null,
                    otpInfoMessage = "6-digit OTP sent to $e164. Enter it below to verify.",
                )
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (forceResend && resendToken != null) {
            builder.setForceResendingToken(resendToken!!)
        }
        runCatching {
            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        }.onFailure { e ->
            _state.value = _state.value.copy(
                otpSending = false,
                otpInfoMessage = null,
                otpErrorMessage = e.localizedMessage ?: "Failed to start SMS verification.",
            )
        }
    }

    fun verifyPhoneOtp(otpCode: String) {
        val verId = _state.value.otpVerificationId
        val digits = otpCode.filter { it.isDigit() }
        if (verId.isNullOrBlank()) {
            _state.value = _state.value.copy(otpErrorMessage = "Request an SMS OTP first.")
            return
        }
        if (digits.length != 6) {
            _state.value = _state.value.copy(otpErrorMessage = "Enter the 6-digit OTP code from SMS.")
            return
        }
        _state.value = _state.value.copy(
            otpVerifying = true,
            otpErrorMessage = null,
            otpInfoMessage = "Verifying OTP...",
        )
        val credential = PhoneAuthProvider.getCredential(verId, digits)
        linkPhoneCredential(credential)
    }

    private fun linkPhoneCredential(credential: PhoneAuthCredential) {
        val user = runCatching { auth.currentUser }.getOrNull()
        if (user == null) {
            _state.value = _state.value.copy(
                otpSending = false,
                otpVerifying = false,
                otpErrorMessage = "Sign in with Google first before verifying your mobile number.",
            )
            return
        }
        user.linkWithCredential(credential)
            .addOnSuccessListener { result ->
                val linkedPhone = result.user?.phoneNumber.orEmpty()
                _state.value = _state.value.copy(
                    phoneNumber = linkedPhone,
                    isPhoneVerified = linkedPhone.isNotBlank(),
                    otpSending = false,
                    otpVerifying = false,
                    otpVerificationId = null,
                    otpErrorMessage = null,
                    otpInfoMessage = "Mobile number verified!",
                )
            }
            .addOnFailureListener { e ->
                if (e is FirebaseAuthUserCollisionException) {
                    _state.value = _state.value.copy(
                        otpSending = false,
                        otpVerifying = false,
                        otpInfoMessage = null,
                        otpErrorMessage = "This mobile number is already linked to another Prof. NEET account.",
                    )
                } else {
                    _state.value = _state.value.copy(
                        otpSending = false,
                        otpVerifying = false,
                        otpInfoMessage = null,
                        otpErrorMessage = e.localizedMessage ?: "Invalid or expired OTP. Please retry.",
                    )
                }
            }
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
