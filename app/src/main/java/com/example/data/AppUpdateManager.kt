package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.example.admin.AdminMonitor
import com.example.admin.AppFeatureFlags
import com.example.admin.RemoteAppConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateNotice(
    val versionKey: String,
    val versionName: String,
    val versionCode: Int,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val forceUpdate: Boolean,
    val source: String, // "ADMIN" or "GITHUB"
    val dismissed: Boolean = false,
)

/**
 * Checks Cloudflare Worker /app/config AND GitHub Releases latest API
 * for new Prof. NEET APK updates and remote feature kill-switches.
 *
 * Opens the direct APK download URL in the system browser/downloader
 * via Intent.ACTION_VIEW — zero REQUEST_INSTALL_PACKAGES permission needed.
 */
object AppUpdateManager {
    private const val TAG = "AppUpdateManager"
    private const val PREFS_NAME = "prof_neet_app_config_prefs"
    private const val KEY_CACHED_CONFIG = "cached_remote_app_config"
    private val ReleaseVersionCodeRegex = Regex("versionCode\\s*=\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/akashsisodiya982-ops/Neet-worl-/releases/latest"
    const val DEFAULT_APK_URL =
        "https://github.com/akashsisodiya982-ops/Neet-worl-/releases/latest/download/Prof-NEET.apk"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _appConfig = MutableStateFlow(RemoteAppConfig())
    val appConfig: StateFlow<RemoteAppConfig> = _appConfig.asStateFlow()

    private val _updateNotice = MutableStateFlow<AppUpdateNotice?>(null)
    val updateNotice: StateFlow<AppUpdateNotice?> = _updateNotice.asStateFlow()

    // Session-only dismissal: banner/dialog returns on every fresh app open until updated
    private var sessionDismissedKey: String = ""

    private fun backendBaseUrl(): String {
        val raw = BuildConfig.PAYMENT_VERIFY_URL.trim()
        if (raw.startsWith("https://", ignoreCase = true)) {
            return raw.removeSuffix("/").removeSuffix("/verify")
        }
        return AdminMonitor.DEFAULT_BACKEND_BASE_URL
    }

    fun applyRemoteConfig(context: Context?, config: RemoteAppConfig) {
        _appConfig.value = config
        context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
            putString(KEY_CACHED_CONFIG, serializeConfig(config))
        }
        evaluateNoticeFromConfig(context, config, githubRelease = null)
    }

    fun loadCachedConfig(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CACHED_CONFIG, null) ?: return
        runCatching {
            val cfg = parseConfig(JSONObject(raw))
            _appConfig.value = cfg
        }
    }

    fun checkForUpdates(context: Context, forceCheck: Boolean = false) {
        val appCtx = context.applicationContext ?: context
        loadCachedConfig(appCtx)

        scope.launch {
            var latestConfig = _appConfig.value
            // 1. Fetch remote feature flags + admin-published APK metadata
            runCatching {
                val (code, body) = httpGet("${backendBaseUrl()}/app/config")
                if (code in 200..299 && body.isNotBlank()) {
                    val obj = JSONObject(body)
                    val cfgObj = obj.optJSONObject("appConfig") ?: obj
                    latestConfig = parseConfig(cfgObj)
                    _appConfig.value = latestConfig
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
                        putString(KEY_CACHED_CONFIG, serializeConfig(latestConfig))
                    }
                }
            }.onFailure {
                Log.w(TAG, "Remote /app/config fetch skipped: ${it.message}")
            }

            // 2. Also inspect latest GitHub Release automatically
            var ghRelease: GitHubReleaseInfo? = null
            runCatching {
                val (code, body) = httpGet(
                    GITHUB_LATEST_RELEASE_API,
                    extraHeaders = mapOf("Accept" to "application/vnd.github+json"),
                )
                if (code in 200..299 && body.isNotBlank()) {
                    val obj = JSONObject(body)
                    val tag = obj.optString("tag_name").trim()
                    val name = obj.optString("name").trim()
                    val notes = obj.optString("body").trim().take(600)
                    var apkUrl = ""
                    val assets = obj.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val aName = asset.optString("name")
                            val dl = asset.optString("browser_download_url")
                            if (aName.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                                apkUrl = dl
                                break
                            }
                        }
                    }
                    if (tag.isNotBlank()) {
                        val parsedCode = ReleaseVersionCodeRegex.find(notes)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ghRelease = GitHubReleaseInfo(
                            tagName = tag,
                            versionCode = parsedCode,
                            title = name.ifBlank { "Prof. NEET $tag" },
                            notes = notes.ifBlank { "New build with improvements and bug fixes." },
                            apkUrl = apkUrl.ifBlank { latestConfig.apkDownloadUrl.ifBlank { DEFAULT_APK_URL } },
                        )
                    }
                }
            }.onFailure {
                Log.w(TAG, "GitHub release check skipped: ${it.message}")
            }

            evaluateNoticeFromConfig(appCtx, latestConfig, ghRelease, ignoreDismissed = forceCheck)
        }
    }

    private fun evaluateNoticeFromConfig(
        context: Context?,
        config: RemoteAppConfig,
        githubRelease: GitHubReleaseInfo?,
        ignoreDismissed: Boolean = false,
    ) {
        val dismissedKey = if (ignoreDismissed) "" else sessionDismissedKey

        val currentCode = BuildConfig.VERSION_CODE
        val currentName = BuildConfig.VERSION_NAME

        val adminHasNewer = config.latestVersionCode > currentCode ||
            compareVersionNames(config.latestVersionName, currentName) > 0

        val ghHasNewer = githubRelease != null && (
            (githubRelease.versionCode != null && githubRelease.versionCode > currentCode) ||
                compareVersionNames(githubRelease.tagName, currentName) > 0
            )

        val notice = when {
            adminHasNewer -> {
                val key = "admin_${config.latestVersionCode}_${config.latestVersionName}"
                val url = config.apkDownloadUrl.takeIf { it.startsWith("https://") } ?: DEFAULT_APK_URL
                AppUpdateNotice(
                    versionKey = key,
                    versionName = config.latestVersionName,
                    versionCode = config.latestVersionCode,
                    title = config.updateTitle.ifBlank { "Prof. NEET v${config.latestVersionName} Available" },
                    releaseNotes = config.updateMessage.ifBlank { "New features, 3D Virtual Lab upgrades, and bug fixes." },
                    apkDownloadUrl = url,
                    forceUpdate = config.forceUpdate,
                    source = "ADMIN",
                    dismissed = !config.forceUpdate && key == dismissedKey,
                )
            }
            ghHasNewer -> {
                val gh = githubRelease ?: return
                val key = "gh_${gh.tagName}"
                AppUpdateNotice(
                    versionKey = key,
                    versionName = gh.tagName.removePrefix("v").removePrefix("V"),
                    versionCode = gh.versionCode ?: (currentCode + 1),
                    title = gh.title,
                    releaseNotes = gh.notes,
                    apkDownloadUrl = gh.apkUrl,
                    forceUpdate = false,
                    source = "GITHUB",
                    dismissed = key == dismissedKey,
                )
            }
            else -> null
        }
        _updateNotice.value = notice
    }

    fun dismissNotice(context: Context, notice: AppUpdateNotice) {
        if (notice.forceUpdate) return
        sessionDismissedKey = notice.versionKey
        _updateNotice.value = notice.copy(dismissed = true)
    }

    fun openApkDownload(context: Context, url: String) {
        val safeUrl = url.trim().takeIf { it.startsWith("https://") } ?: DEFAULT_APK_URL
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Log.e(TAG, "Could not open APK URL: $safeUrl", it)
        }
    }

    fun parseConfig(json: JSONObject): RemoteAppConfig {
        val fObj = json.optJSONObject("features") ?: JSONObject()
        return RemoteAppConfig(
            latestVersionCode = json.optInt("latestVersionCode", 8),
            latestVersionName = json.optString("latestVersionName", "1.7").ifBlank { "1.7" },
            updateTitle = json.optString("updateTitle", "Prof. NEET Update Available"),
            updateMessage = json.optString("updateMessage", "Security hardening and upgraded features."),
            apkDownloadUrl = json.optString("apkDownloadUrl", DEFAULT_APK_URL)
                .takeIf { it.startsWith("https://") } ?: DEFAULT_APK_URL,
            forceUpdate = json.optBoolean("forceUpdate", false),
            aiVirtualLabDailyFreeLimit = json.optInt("aiVirtualLabDailyFreeLimit", 5).coerceIn(0, 100),
            features = AppFeatureFlags(
                aiVirtualLab = fObj.optBoolean("aiVirtualLab", true),
                geminiDirect = fObj.optBoolean("geminiDirect", true),
                aiMentor = fObj.optBoolean("aiMentor", true),
                doubtSolver = fObj.optBoolean("doubtSolver", true),
                pdfAiReader = fObj.optBoolean("pdfAiReader", true),
                drillGenerator = fObj.optBoolean("drillGenerator", true),
                updateBanner = fObj.optBoolean("updateBanner", true),
                requirePhoneOtp = fObj.optBoolean("requirePhoneOtp", false),
            ),
            updatedAtMs = json.optLong("updatedAtMs", 0L),
        )
    }

    private fun serializeConfig(config: RemoteAppConfig): String = JSONObject().apply {
        put("latestVersionCode", config.latestVersionCode)
        put("latestVersionName", config.latestVersionName)
        put("updateTitle", config.updateTitle)
        put("updateMessage", config.updateMessage)
        put("apkDownloadUrl", config.apkDownloadUrl)
        put("forceUpdate", config.forceUpdate)
        put("aiVirtualLabDailyFreeLimit", config.aiVirtualLabDailyFreeLimit)
        put("updatedAtMs", config.updatedAtMs)
        put(
            "features",
            JSONObject().apply {
                put("aiVirtualLab", config.features.aiVirtualLab)
                put("geminiDirect", config.features.geminiDirect)
                put("aiMentor", config.features.aiMentor)
                put("doubtSolver", config.features.doubtSolver)
                put("pdfAiReader", config.features.pdfAiReader)
                put("drillGenerator", config.features.drillGenerator)
                put("updateBanner", config.features.updateBanner)
                put("requirePhoneOtp", config.features.requirePhoneOtp)
            },
        )
    }.toString()

    internal fun compareVersionNames(remote: String, local: String): Int {
        val rParts = extractNumericParts(remote)
        val lParts = extractNumericParts(local)
        if (rParts.isEmpty() || lParts.isEmpty()) return 0
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    private fun extractNumericParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .substringBefore(" ")
        return cleaned.split(".")
            .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    }

    private fun httpGet(
        urlStr: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "ProfNEET-Android/${BuildConfig.VERSION_NAME}")
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
            return code to body
        } finally {
            conn?.disconnect()
        }
    }

    private data class GitHubReleaseInfo(
        val tagName: String,
        val versionCode: Int?,
        val title: String,
        val notes: String,
        val apkUrl: String,
    )
}
