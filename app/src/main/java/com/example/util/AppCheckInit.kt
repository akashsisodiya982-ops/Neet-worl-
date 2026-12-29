package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.example.admin.AdminMonitor
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val EMULATOR_MODE_PREFS = "prof_neet_appcheck_meta"
private const val EMULATOR_TOKEN_FLAG = "aistudio_debug_token_injected"
private const val PHONE_DEBUG_MODE_FLAG = "phone_debug_token_mode"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PLACEHOLDER_SITE_KEY = "recaptcha-site-key-pending-publish"

private val factoryInstalledInProcess = AtomicBoolean(false)

@Volatile
var activeAppCheckProvider: String = "Uninitialized"
    private set

@Volatile
var appCheckInitError: String? = null
    private set

@SuppressLint("ApplySharedPref", "DiscouragedApi")
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appContext = context.applicationContext ?: context
        val metaPrefs = appContext.getSharedPreferences(EMULATOR_MODE_PREFS, Context.MODE_PRIVATE)
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            // Synchronous commit guarantees secret availability before factory init.
            debugPrefs.edit(commit = true) {
                putString(DEBUG_SECRET_KEY, debugToken)
            }
            metaPrefs.edit(commit = true) {
                putBoolean(EMULATOR_TOKEN_FLAG, true)
            }
            if (factoryInstalledInProcess.compareAndSet(false, true)) {
                val appCheck = FirebaseAppCheck.getInstance()
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheck.setTokenAutoRefreshEnabled(true)
            }
            activeAppCheckProvider = "DebugToken (Emulator)"
            appCheckInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory installed (emulator debug mode).")
            return
        }

        if (factoryInstalledInProcess.get()) {
            return
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG && metaPrefs.getBoolean(EMULATOR_TOKEN_FLAG, false)) {
            if (factoryInstalledInProcess.compareAndSet(false, true)) {
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheck.setTokenAutoRefreshEnabled(true)
            }
            activeAppCheckProvider = "DebugToken (Emulator)"
            appCheckInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory preserved (emulator session).")
            return
        }

        if (BuildConfig.DEBUG && metaPrefs.getBoolean(PHONE_DEBUG_MODE_FLAG, false)) {
            // Ensure a persistent UUID debug secret exists before installing DebugAppCheckProviderFactory
            // so phones without PC/Logcat can view/copy/paste the exact token directly in-app.
            getOrCreatePhoneDebugToken(appContext)
            if (factoryInstalledInProcess.compareAndSet(false, true)) {
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheck.setTokenAutoRefreshEnabled(true)
            }
            activeAppCheckProvider = "DebugToken (Phone)"
            appCheckInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory installed (phone debug mode).")
            return
        }

        // Direct website APK release builds and phone debug builds (without emulator Intent extra):
        // use reCAPTCHA Enterprise so every user verifies automatically once SHA-256 is registered.
        val resId = appContext.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            appContext.packageName
        )
        if (resId == 0) {
            activeAppCheckProvider = "MissingKey"
            appCheckInitError = "recaptcha_site_key resource not found"
            Log.e(TAG, appCheckInitError.orEmpty())
            return
        }

        val siteKey = appContext.getString(resId).trim()
        if (siteKey.isNotEmpty() && siteKey != PLACEHOLDER_SITE_KEY) {
            if (factoryInstalledInProcess.compareAndSet(false, true)) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                appCheck.setTokenAutoRefreshEnabled(true)
            }
            activeAppCheckProvider = "reCAPTCHA"
            appCheckInitError = null
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        } else {
            activeAppCheckProvider = "MissingKey"
            appCheckInitError = "recaptcha_site_key is blank or placeholder"
            Log.e(TAG, appCheckInitError.orEmpty())
        }
    } catch (e: Exception) {
        activeAppCheckProvider = "Error"
        appCheckInitError = e.localizedMessage ?: e::class.java.simpleName
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun isEmulatorAppCheckSession(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return BuildConfig.DEBUG &&
        appContext.getSharedPreferences(EMULATOR_MODE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(EMULATOR_TOKEN_FLAG, false)
}

fun isPhoneDebugTokenMode(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return BuildConfig.DEBUG &&
        appContext.getSharedPreferences(EMULATOR_MODE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(PHONE_DEBUG_MODE_FLAG, false)
}

@SuppressLint("ApplySharedPref")
fun getOrCreatePhoneDebugToken(context: Context): String {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    }
    val persistenceKey = FirebaseApp.getInstance().persistenceKey
    val debugPrefs = appContext.getSharedPreferences(
        "$DEBUG_STORE_PREFIX$persistenceKey",
        Context.MODE_PRIVATE
    )
    val existing = debugPrefs.getString(DEBUG_SECRET_KEY, null)?.trim().orEmpty()
    if (existing.isNotEmpty()) return existing

    val generated = UUID.randomUUID().toString()
    debugPrefs.edit(commit = true) {
        putString(DEBUG_SECRET_KEY, generated)
    }
    return generated
}

@SuppressLint("ApplySharedPref")
fun savePhoneAppCheckMode(
    context: Context,
    useDebugToken: Boolean,
    customDebugToken: String? = null,
) {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    }
    val metaPrefs = appContext.getSharedPreferences(EMULATOR_MODE_PREFS, Context.MODE_PRIVATE)
    metaPrefs.edit(commit = true) {
        putBoolean(PHONE_DEBUG_MODE_FLAG, useDebugToken)
    }
    if (useDebugToken) {
        val cleaned = customDebugToken?.trim().orEmpty()
        if (cleaned.isNotEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            debugPrefs.edit(commit = true) {
                putString(DEBUG_SECRET_KEY, cleaned)
            }
        } else {
            getOrCreatePhoneDebugToken(appContext)
        }
    }
}

fun testLiveAppCheckToken(
    forceRefresh: Boolean = true,
    onResult: (Result<String>) -> Unit,
) {
    try {
        FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh)
            .addOnSuccessListener { result ->
                val len = result.token.length
                onResult(Result.success("App Check token generated ($len chars)."))
            }
            .addOnFailureListener { exc ->
                onResult(Result.failure(exc))
            }
    } catch (e: Exception) {
        onResult(Result.failure(e))
    }
}

@SuppressLint("DiscouragedApi")
fun getFirebaseAppCheckConsoleUrl(context: Context): String {
    val appContext = context.applicationContext ?: context
    val resId = appContext.resources.getIdentifier("project_id", "string", appContext.packageName)
    val projectId = if (resId != 0) appContext.getString(resId).trim() else ""
    return if (projectId.isNotEmpty()) {
        "https://console.firebase.google.com/project/$projectId/appcheck/apps"
    } else {
        "https://console.firebase.google.com/"
    }
}

fun restartAppForAppCheck(context: Context) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    val component = launchIntent.component ?: return
    val restartIntent = Intent.makeRestartActivityTask(component)
    context.startActivity(restartIntent)
    exitProcess(0)
}

fun isAppCheckErrorText(message: String): Boolean {
    return message.contains("App Check", ignoreCase = true) ||
        message.contains("appcheck", ignoreCase = true) ||
        message.contains("attestation", ignoreCase = true)
}

fun isStreamOrSerializationError(e: Throwable): Boolean {
    var current: Throwable? = e
    var depth = 0
    while (current != null && depth < 6) {
        val name = current.javaClass.simpleName.lowercase()
        val msg = current.message.orEmpty().lowercase()
        if (name.contains("serialization") ||
            name.contains("eof") ||
            name.contains("socket") ||
            msg.contains("expected end of") ||
            msg.contains("json input") ||
            msg.contains("unexpected eof") ||
            msg.contains("had 'eof'") ||
            msg.contains("end of input") ||
            msg.contains("unexpected end") ||
            msg.contains("unexpected token") ||
            msg.contains("incomplete") ||
            msg.contains("malformed") ||
            msg.contains("connection reset") ||
            msg.contains("broken pipe") ||
            msg.contains("premature") ||
            msg.contains("socket closed") ||
            msg.contains("stream was reset")
        ) {
            return true
        }
        current = current.cause
        depth++
    }
    return false
}

fun formatFriendlyAiError(e: Exception, fallback: String): String {
    val msg = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}"
    return when {
        msg.contains("FirebaseApp is not initialized", ignoreCase = true) ||
            msg.contains("Default FirebaseApp", ignoreCase = true) -> {
            AdminMonitor.reportIssue("Firebase Config", msg.ifBlank { fallback }, "CRITICAL")
            if (BuildConfig.DEBUG) {
                "Is APK me Firebase config (google-services.json) missing hai. GitHub Settings → Secrets me 'GOOGLE_SERVICES_JSON' add karke naya APK build karein."
            } else {
                "App configuration error. Please download the latest Prof. NEET APK from the official website."
            }
        }

        msg.contains("App Check token is invalid", ignoreCase = true) ||
            msg.contains("app check", ignoreCase = true) ||
            msg.contains("attestation", ignoreCase = true) -> {
            AdminMonitor.reportIssue("App Check / AI", msg.ifBlank { fallback }, "CRITICAL")
            if (BuildConfig.DEBUG) {
                val detail = appCheckInitError?.let { " ($it)" }.orEmpty()
                "Firebase App Check verify nahi hua [Provider: $activeAppCheckProvider$detail]. Neeche 'Fix App Check' par tap karke Debug Token ya reCAPTCHA setup karein."
            } else {
                "Security verification failed. Please download the latest Prof. NEET APK from the official website and check your internet connection and device date/time."
            }
        }

        isStreamOrSerializationError(e) -> {
            if (!BuildConfig.DEBUG) {
                AdminMonitor.reportIssue("AI Stream / Network", msg.take(240).ifBlank { fallback }, "WARNING")
            }
            "Network hiccup while reading AI reply. Please tap Send again."
        }

        msg.contains("Something unexpected", ignoreCase = true) -> {
            AdminMonitor.reportIssue("AI Mentor / MCQ", e.cause?.localizedMessage ?: fallback, "WARNING")
            val causeText = e.cause?.localizedMessage?.takeIf { it.isNotBlank() }
            if (causeText != null && e.cause?.let { isStreamOrSerializationError(it) } == true) {
                "Network hiccup while reading AI reply. Please tap Send again."
            } else {
                causeText ?: "Connection hiccup while generating response. Please retry."
            }
        }

        else -> {
            if (!BuildConfig.DEBUG) {
                AdminMonitor.reportIssue("AI Feature", msg.take(240).ifBlank { fallback }, "ERROR")
            }
            e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        }
    }
}
