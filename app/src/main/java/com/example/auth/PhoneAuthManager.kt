package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

enum class PhoneAuthStep {
    ENTER_PHONE,
    ENTER_OTP,
}

data class PhoneAuthUiState(
    val isAuthenticated: Boolean = false,
    val verifiedPhoneE164: String? = null,
    val phoneInput: String = "",
    val step: PhoneAuthStep = PhoneAuthStep.ENTER_PHONE,
    val isLoading: Boolean = false,
    val resendSecondsRemaining: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val verifiedLocalPhone10: String
        get() = verifiedPhoneE164
            .orEmpty()
            .replace(Regex("\\D"), "")
            .takeLast(10)
            .takeIf { it.length == 10 }
            .orEmpty()

    val maskedPhoneLabel: String
        get() {
            val p10 = verifiedLocalPhone10
            return if (p10.length == 10) "+91 ••••• ${p10.takeLast(5)}" else verifiedPhoneE164.orEmpty()
        }
}

/**
 * Real Firebase Phone Number OTP authentication manager.
 * Requires Phone Sign-In enabled in Firebase Console -> Authentication -> Sign-in method -> Phone.
 * Also relies on Firebase App Check (reCAPTCHA Enterprise) + APK signing SHA-256 registered in Firebase.
 */
class PhoneAuthManager {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null

    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    private val _state = MutableStateFlow(loadInitialAuthState())
    val state: StateFlow<PhoneAuthUiState> = _state.asStateFlow()

    private fun loadInitialAuthState(): PhoneAuthUiState {
        return try {
            val user = auth.currentUser
            val phone = user?.phoneNumber?.takeIf { it.isNotBlank() }
            PhoneAuthUiState(
                isAuthenticated = user != null && phone != null,
                verifiedPhoneE164 = phone,
                phoneInput = phone.orEmpty().removePrefix("+91"),
            )
        } catch (e: Exception) {
            Log.e(TAG, "FirebaseAuth not ready yet", e)
            PhoneAuthUiState()
        }
    }

    fun updatePhoneInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(10)
        _state.value = _state.value.copy(
            phoneInput = digits,
            errorMessage = null,
        )
    }

    fun backToPhoneStep() {
        countdownJob?.cancel()
        _state.value = _state.value.copy(
            step = PhoneAuthStep.ENTER_PHONE,
            isLoading = false,
            resendSecondsRemaining = 0,
            statusMessage = null,
            errorMessage = null,
        )
    }

    fun sendOtp(context: Context, isResend: Boolean = false) {
        val digits = _state.value.phoneInput.filter { it.isDigit() }
        if (!INDIAN_MOBILE_RE.matches(digits)) {
            _state.value = _state.value.copy(
                errorMessage = "Please enter a valid 10-digit Indian mobile number."
            )
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            _state.value = _state.value.copy(
                errorMessage = "Unable to start OTP verification from this screen."
            )
            return
        }
        val e164 = "+91$digits"

        _state.value = _state.value.copy(
            isLoading = true,
            errorMessage = null,
            statusMessage = "Sending OTP to $e164...",
        )

        try {
            val builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(e164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)

            if (isResend && resendToken != null) {
                builder.setForceResendingToken(resendToken!!)
            }

            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "verifyPhoneNumber failed", e)
            _state.value = _state.value.copy(
                isLoading = false,
                statusMessage = null,
                errorMessage = friendlyAuthError(e),
            )
        }
    }

    fun verifyOtp(rawOtp: String) {
        val code = rawOtp.filter { it.isDigit() }.take(6)
        if (code.length != 6) {
            _state.value = _state.value.copy(
                errorMessage = "Please enter the complete 6-digit OTP code."
            )
            return
        }
        val vid = verificationId
        if (vid.isNullOrBlank()) {
            _state.value = _state.value.copy(
                errorMessage = "OTP session expired. Please request a new OTP."
            )
            return
        }
        _state.value = _state.value.copy(
            isLoading = true,
            errorMessage = null,
            statusMessage = "Verifying OTP...",
        )
        val credential = PhoneAuthProvider.getCredential(vid, code)
        signInWithCredential(credential)
    }

    fun signOut() {
        countdownJob?.cancel()
        runCatching { auth.signOut() }
        verificationId = null
        resendToken = null
        _state.value = PhoneAuthUiState()
    }

    fun clearTransientMessage() {
        _state.value = _state.value.copy(errorMessage = null, statusMessage = null)
    }

    fun dispose() {
        countdownJob?.cancel()
        scope.cancel()
    }

    private val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            _state.value = _state.value.copy(
                isLoading = true,
                statusMessage = "OTP verified automatically. Signing you in...",
                errorMessage = null,
            )
            signInWithCredential(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(TAG, "Phone OTP verification failed", e)
            _state.value = _state.value.copy(
                isLoading = false,
                statusMessage = null,
                errorMessage = friendlyAuthError(e),
            )
        }

        override fun onCodeSent(
            newVerificationId: String,
            token: PhoneAuthProvider.ForceResendingToken,
        ) {
            verificationId = newVerificationId
            resendToken = token
            _state.value = _state.value.copy(
                isLoading = false,
                step = PhoneAuthStep.ENTER_OTP,
                statusMessage = "6-digit OTP sent to +91 ${_state.value.phoneInput}.",
                errorMessage = null,
            )
            startResendCountdown()
        }
    }

    private fun signInWithCredential(credential: PhoneAuthCredential) {
        auth.signInWithCredential(credential)
            .addOnSuccessListener { result ->
                countdownJob?.cancel()
                val verifiedPhone = result.user?.phoneNumber
                    ?: "+91${_state.value.phoneInput}"
                _state.value = _state.value.copy(
                    isAuthenticated = true,
                    verifiedPhoneE164 = verifiedPhone,
                    isLoading = false,
                    resendSecondsRemaining = 0,
                    statusMessage = "Mobile number verified!",
                    errorMessage = null,
                )
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "signInWithCredential failed", e)
                _state.value = _state.value.copy(
                    isLoading = false,
                    statusMessage = null,
                    errorMessage = friendlyAuthError(e),
                )
            }
    }

    private fun startResendCountdown() {
        countdownJob?.cancel()
        countdownJob = scope.launch {
            for (sec in 60 downTo 0) {
                _state.value = _state.value.copy(resendSecondsRemaining = sec)
                if (sec > 0) delay(1_000L)
            }
        }
    }

    private fun friendlyAuthError(e: Exception): String {
        return when (e) {
            is FirebaseAuthInvalidCredentialsException ->
                "Invalid mobile number or OTP code. Please check and try again."
            is FirebaseTooManyRequestsException ->
                "Too many OTP attempts. Please wait a few minutes before retrying."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phone OTP login is not enabled in Firebase Console yet. Enable Authentication → Phone."
                "ERROR_SESSION_EXPIRED" ->
                    "OTP expired. Please tap Resend OTP."
                "ERROR_INVALID_VERIFICATION_CODE" ->
                    "Wrong OTP code. Please check the SMS and enter again."
                else -> e.localizedMessage ?: "OTP verification failed. Please retry."
            }
            else -> e.localizedMessage ?: "Could not verify phone number right now. Check your internet connection."
        }
    }

    companion object {
        private const val TAG = "ProfNeetPhoneAuth"
        private val INDIAN_MOBILE_RE = Regex("^[6-9]\\d{9}$")
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
