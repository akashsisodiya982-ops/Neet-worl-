package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val EMULATOR_MODE_PREFS = "prof_neet_appcheck_meta"
private const val EMULATOR_TOKEN_FLAG = "aistudio_debug_token_injected"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PLACEHOLDER_SITE_KEY = "recaptcha-site-key-pending-publish"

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

        val appCheck = FirebaseAppCheck.getInstance()
        val metaPrefs = context.getSharedPreferences(EMULATOR_MODE_PREFS, Context.MODE_PRIVATE)
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = context.getSharedPreferences(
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
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            activeAppCheckProvider = "DebugToken (Emulator)"
            appCheckInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory installed (emulator debug mode).")
            return
        }

        if (BuildConfig.DEBUG && metaPrefs.getBoolean(EMULATOR_TOKEN_FLAG, false)) {
            // Preserve emulator debug mode across Activity recreation/rotation.
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            activeAppCheckProvider = "DebugToken (Emulator)"
            appCheckInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory preserved (emulator session).")
            return
        }

        // Real phones (including GitHub-built debug APKs without emulator Intent extra) and releases
        // must use reCAPTCHA Enterprise instead of generating an unregistered random debug token.
        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        if (resId == 0) {
            activeAppCheckProvider = "MissingKey"
            appCheckInitError = "recaptcha_site_key resource not found"
            Log.e(TAG, appCheckInitError.orEmpty())
            return
        }

        val siteKey = context.getString(resId).trim()
        if (siteKey.isNotEmpty() && siteKey != PLACEHOLDER_SITE_KEY) {
            appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            appCheck.setTokenAutoRefreshEnabled(true)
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

fun formatFriendlyAiError(e: Exception, fallback: String): String {
    val msg = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}"
    return when {
        msg.contains("FirebaseApp is not initialized", ignoreCase = true) ||
            msg.contains("Default FirebaseApp", ignoreCase = true) ->
            "Is APK me Firebase config (google-services.json) missing hai. GitHub Settings → Secrets me 'GOOGLE_SERVICES_JSON' add karke naya APK build karein."

        msg.contains("App Check token is invalid", ignoreCase = true) ||
            msg.contains("app check", ignoreCase = true) -> {
            val detail = appCheckInitError?.let { " ($it)" }.orEmpty()
            "Firebase App Check verify nahi hua [Provider: $activeAppCheckProvider$detail]. Agar aap purana APK chala rahe hain to GitHub se naya updated APK install karein. Agar phir bhi error aaye to Firebase Console → App Check → Apps → Prof. NEET me reCAPTCHA/SHA-256 ya debug token verify karein."
        }

        msg.contains("Something unexpected", ignoreCase = true) ->
            e.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Connection hiccup while generating response. Please retry."

        else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
    }
}
