package com.example.data

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.admin.AdminMonitor
import com.example.admin.StudentAiModelOption
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class StudentAiCatalogResult(
    val ok: Boolean,
    val models: List<StudentAiModelOption> = emptyList(),
    val elevenLabsConfigured: Boolean = false,
    val elevenLabsEnabled: Boolean = true,
    val elevenLabsRemainingChars: Int = 0,
    val elevenLabsMonthlyLimit: Int = 10_000,
    val elevenLabsStatusLabel: String = "NEEDS KEY",
    val error: String = "",
)

data class StudentModelTestResult(
    val ok: Boolean,
    val latencyMs: Long = 0L,
    val replyPreview: String = "",
    val errorMessage: String = "",
)

data class ElevenLabsTtsResult(
    val ok: Boolean,
    val audioBytes: ByteArray? = null,
    val fallbackToDeviceTts: Boolean = true,
    val reason: String = "",
    val remainingChars: Int = 0,
)

data class MultiAiRouteResult(
    val ok: Boolean,
    val text: String,
    val provider: String,
    val model: String,
    val cached: Boolean,
    val crossCheckNote: String = "",
    val fallbackMessage: String = "",
)

data class MultiAiLocalStats(
    val cacheHits: Int = 0,
    val dedupPrevented: Int = 0,
    val serverFreeCalls: Int = 0,
    val geminiClientFallbacks: Int = 0,
)

/**
 * Smart Free-Only Multi-AI Router Client.
 *
 * Flow:
 * 1. Check in-memory answer cache (instant, ₹0, 0 tokens).
 * 2. Prevent duplicate concurrent identical requests.
 * 3. Optional call to Cloudflare Worker POST /ai/route (Groq + OpenRouter :free locked).
 * 4. Seamless fallback to existing Firebase AI Logic (Google Gemini free tier).
 *
 * ZERO paid API keys exist in the APK and ZERO paid calls can ever trigger automatically.
 */
object MultiAiRouterClient {
    private const val TAG = "MultiAiRouter"
    private const val CACHE_MAX_ENTRIES = 60
    private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
    private const val DEDUP_WINDOW_MS = 2_500L

    private data class CacheEntry(val text: String, val provider: String, val model: String, val savedAtMs: Long)

    private val localCache = LinkedHashMap<String, CacheEntry>(32, 0.75f, true)
    private val recentCallTimestamps = ConcurrentHashMap<String, Long>()
    private val cacheHits = AtomicInteger(0)
    private val dedupPrevented = AtomicInteger(0)
    private val serverFreeCalls = AtomicInteger(0)
    private val geminiFallbacks = AtomicInteger(0)

    private const val PREFS_NAME = "prof_neet_ai_selector"
    private const val KEY_SELECTED_MODEL = "selected_model_id"

    private val _selectedModelId = MutableStateFlow("auto")
    val selectedModelId: StateFlow<String> = _selectedModelId.asStateFlow()

    @Volatile
    private var prefsLoaded = false

    fun ensurePrefsLoaded(context: Context) {
        if (prefsLoaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _selectedModelId.value = prefs.getString(KEY_SELECTED_MODEL, "auto").orEmpty().ifBlank { "auto" }
        prefsLoaded = true
    }

    fun selectModel(context: Context, modelId: String) {
        val clean = modelId.trim().ifBlank { "auto" }
        _selectedModelId.value = clean
        prefsLoaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_MODEL, clean)
            .apply()
        val email = runCatching { Firebase.auth.currentUser?.email.orEmpty() }.getOrDefault("")
        if (email.isNotBlank() && !AdminMonitor.isAdminEmail(email)) {
            AdminMonitor.reportActivity(
                context = context,
                email = email,
                screen = "AI Model Selector",
                action = "Switched AI model to ${selectedModelShortLabel(clean)}",
                force = true,
            )
        }
    }

    fun selectedModelShortLabel(modelId: String = _selectedModelId.value): String {
        if (modelId.isBlank() || modelId == "auto") return "Auto AI"
        if (modelId.startsWith("gemini:")) return "Gemini"
        val modelPart = modelId.substringAfter(":", modelId)
        return when {
            modelPart.contains("120b") -> "GPT-120B"
            modelPart.contains("20b") -> "GPT-20B"
            modelPart.contains("qwen3-32b") -> "Qwen3 32B"
            modelPart.contains("qwen-2.5-72b") -> "Qwen 72B"
            modelPart.contains("deepseek-r1") -> "DeepSeek R1"
            modelPart.contains("llama-4-scout") -> "Llama4 Vision"
            modelPart.contains("llama-3.3-70b") -> "Llama 70B"
            modelPart.contains("nemotron-3-ultra") -> "Nemotron 550B"
            modelPart.contains("nemotron-3.5-super-vl") -> "Nemotron VL"
            modelPart.contains("nemotron-3.5-lightning") -> "Lightning"
            modelPart.contains("gemma-3-27b") -> "Gemma 27B"
            modelPart.contains("gpt-4o-mini") -> "GPT-4o Mini"
            modelPart.contains("mistral") -> "Mistral"
            modelPart.contains("command-a") -> "Cohere"
            modelPart == "openrouter/free" -> "OR Auto Free"
            else -> modelPart.substringAfterLast("/").take(14)
        }
    }

    private fun backendBaseUrl(): String {
        val raw = BuildConfig.PAYMENT_VERIFY_URL.trim()
        if (raw.startsWith("https://", ignoreCase = true)) {
            return raw.removeSuffix("/").removeSuffix("/verify")
        }
        return AdminMonitor.DEFAULT_BACKEND_BASE_URL
    }

    fun snapshotStats(): MultiAiLocalStats = MultiAiLocalStats(
        cacheHits = cacheHits.get(),
        dedupPrevented = dedupPrevented.get(),
        serverFreeCalls = serverFreeCalls.get(),
        geminiClientFallbacks = geminiFallbacks.get(),
    )

    fun recordGeminiFallback() {
        geminiFallbacks.incrementAndGet()
    }

    private fun makeCacheKey(taskKind: AiTaskKind, language: TeachingLanguage, prompt: String): String {
        val norm = prompt.lowercase().replace(Regex("\\s+"), " ").trim().take(400)
        return "${taskKind.apiCode}|${language.name}|$norm"
    }

    fun getCached(taskKind: AiTaskKind, language: TeachingLanguage, prompt: String): MultiAiRouteResult? {
        val key = makeCacheKey(taskKind, language, prompt)
        val entry = synchronized(localCache) { localCache[key] } ?: return null
        if (System.currentTimeMillis() - entry.savedAtMs > CACHE_TTL_MS) {
            synchronized(localCache) { localCache.remove(key) }
            return null
        }
        cacheHits.incrementAndGet()
        return MultiAiRouteResult(
            ok = true,
            text = entry.text,
            provider = "local_cache (${entry.provider})",
            model = entry.model,
            cached = true,
        )
    }

    fun putCached(
        taskKind: AiTaskKind,
        language: TeachingLanguage,
        prompt: String,
        text: String,
        provider: String,
        model: String,
    ) {
        if (text.isBlank()) return
        val key = makeCacheKey(taskKind, language, prompt)
        synchronized(localCache) {
            localCache[key] = CacheEntry(text, provider, model, System.currentTimeMillis())
            while (localCache.size > CACHE_MAX_ENTRIES) {
                val oldestKey = localCache.keys.firstOrNull() ?: break
                localCache.remove(oldestKey)
            }
        }
    }

    fun shouldThrottleDuplicate(taskKind: AiTaskKind, language: TeachingLanguage, prompt: String): Boolean {
        val key = makeCacheKey(taskKind, language, prompt)
        val now = System.currentTimeMillis()
        val prev = recentCallTimestamps[key] ?: 0L
        if (now - prev < DEDUP_WINDOW_MS) {
            dedupPrevented.incrementAndGet()
            return true
        }
        recentCallTimestamps[key] = now
        return false
    }

    /**
     * Calls the Cloudflare Worker's free-only Multi-AI Router (Groq / OpenRouter :free).
     * Never throws; returns ok=false when keys aren't set or free quotas are exhausted so
     * caller smoothly falls back to Firebase AI Logic (Gemini free tier).
     */
    suspend fun tryRouteViaServerFree(
        taskKind: AiTaskKind,
        prompt: String,
        language: TeachingLanguage,
        requireJson: Boolean = false,
        verifySecondModel: Boolean = false,
    ): MultiAiRouteResult = withContext(Dispatchers.IO) {
        if (!requireJson) {
            getCached(taskKind, language, prompt)?.let { return@withContext it }
        }
        val userEmail = runCatching { Firebase.auth.currentUser?.email.orEmpty() }.getOrDefault("")
        var conn: HttpURLConnection? = null
        val selected = _selectedModelId.value
        val prefProvider = if (selected != "auto" && selected.contains(":")) selected.substringBefore(":") else ""
        val prefModel = if (selected != "auto" && selected.contains(":")) selected.substringAfter(":") else ""

        try {
            val payload = JSONObject().apply {
                put("taskType", taskKind.apiCode)
                put("prompt", prompt.take(7800))
                put("language", language.name)
                put("requireJson", requireJson)
                put("verifySecondModel", verifySecondModel)
                put("appVersion", BuildConfig.VERSION_NAME)
                if (userEmail.isNotBlank()) put("userEmail", userEmail)
                if (prefProvider.isNotBlank() && prefModel.isNotBlank()) {
                    put("preferredProvider", prefProvider)
                    put("preferredModel", prefModel)
                }
            }
            conn = (URL("${backendBaseUrl()}/ai/route").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
            if (code !in 200..299) {
                return@withContext MultiAiRouteResult(
                    ok = false,
                    text = "",
                    provider = "server",
                    model = "",
                    cached = false,
                    fallbackMessage = runCatching { JSONObject(body).optString("userMessage") }.getOrDefault(""),
                )
            }
            val json = JSONObject(body)
            if (json.optBoolean("ok", false)) {
                val reply = json.optString("text").trim()
                val provider = json.optString("provider", "groq/openrouter")
                val model = json.optString("model", "free")
                val cached = json.optBoolean("cached", false)
                val crossCheck = json.optString("crossCheckNote", "")
                if (reply.isNotBlank()) {
                    serverFreeCalls.incrementAndGet()
                    if (!requireJson && !cached) {
                        putCached(taskKind, language, prompt, reply, provider, model)
                    }
                    return@withContext MultiAiRouteResult(
                        ok = true,
                        text = reply,
                        provider = provider,
                        model = model,
                        cached = cached,
                        crossCheckNote = crossCheck,
                    )
                }
            }
            MultiAiRouteResult(
                ok = false,
                text = "",
                provider = "server",
                model = "",
                cached = false,
                fallbackMessage = json.optString("userMessage", ""),
            )
        } catch (e: Exception) {
            Log.d(TAG, "Server free router skipped, using Gemini: ${e.message}")
            MultiAiRouteResult(ok = false, text = "", provider = "server", model = "", cached = false)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Fetches the live free AI model catalog + task recommendations + ElevenLabs free-tier status
     * for students from GET /ai/models. Never exposes any API keys.
     */
    suspend fun fetchStudentModels(): StudentAiCatalogResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("${backendBaseUrl()}/ai/models").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
            if (code !in 200..299 || body.isBlank()) {
                return@withContext StudentAiCatalogResult(
                    ok = false,
                    error = "Could not load live models (HTTP $code).",
                )
            }
            val root = JSONObject(body)
            val arr = root.optJSONArray("models")
            val models = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            StudentAiModelOption(
                                id = o.optString("id"),
                                provider = o.optString("provider"),
                                model = o.optString("model"),
                                displayName = o.optString("displayName"),
                                bestFor = o.optString("bestFor", "General NEET Study"),
                                taskHint = o.optString("taskHint"),
                                configured = o.optBoolean("configured", false),
                                enabled = o.optBoolean("enabled", true),
                                inCooldown = o.optBoolean("inCooldown", false),
                                remainingToday = o.optInt("remainingToday", 0),
                                dailyFreeLimit = o.optInt("dailyFreeLimit", 0),
                                statusLabel = o.optString("statusLabel", "NEEDS KEY"),
                            )
                        )
                    }
                }
            }
            val elObj = root.optJSONObject("elevenLabs") ?: JSONObject()
            StudentAiCatalogResult(
                ok = true,
                models = models,
                elevenLabsConfigured = elObj.optBoolean("configured", false),
                elevenLabsEnabled = elObj.optBoolean("enabled", true),
                elevenLabsRemainingChars = elObj.optInt("remainingChars", 0),
                elevenLabsMonthlyLimit = elObj.optInt("monthlyCharLimit", 10_000),
                elevenLabsStatusLabel = elObj.optString("statusLabel", "NEEDS KEY"),
            )
        } catch (e: Exception) {
            StudentAiCatalogResult(
                ok = false,
                error = "Network error: ${e.localizedMessage ?: "Unable to fetch AI models"}",
            )
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Runs a real live ping test against one specific student-selected model via /ai/route.
     */
    suspend fun testStudentModel(provider: String, model: String): StudentModelTestResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val userEmail = runCatching { Firebase.auth.currentUser?.email.orEmpty() }.getOrDefault("")
            var conn: HttpURLConnection? = null
            try {
                val payload = JSONObject().apply {
                    put("taskType", "FAST")
                    put("prompt", "Reply with exact short greeting: Ready for NEET!")
                    put("language", "ENGLISH")
                    put("preferredProvider", provider)
                    put("preferredModel", model)
                    put("testOnly", true)
                    put("strictModel", true)
                    put("appVersion", BuildConfig.VERSION_NAME)
                    if (userEmail.isNotBlank()) put("userEmail", userEmail)
                }
                conn = (URL("${backendBaseUrl()}/ai/route").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8_000
                    readTimeout = 18_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                    outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
                val elapsed = System.currentTimeMillis() - start
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (code in 200..299 && json?.optBoolean("ok", false) == true) {
                    val reply = json.optString("text").trim().take(120)
                    return@withContext StudentModelTestResult(
                        ok = true,
                        latencyMs = json.optLong("latencyMs", elapsed),
                        replyPreview = reply.ifBlank { "OK" },
                    )
                }
                val msg = json?.optString("userMessage").orEmpty()
                    .ifBlank { json?.optString("error").orEmpty() }
                    .ifBlank { "Model unavailable (HTTP $code)." }
                StudentModelTestResult(
                    ok = false,
                    latencyMs = elapsed,
                    errorMessage = msg,
                )
            } catch (e: Exception) {
                StudentModelTestResult(
                    ok = false,
                    latencyMs = System.currentTimeMillis() - start,
                    errorMessage = e.localizedMessage ?: "Connection failed.",
                )
            } finally {
                conn?.disconnect()
            }
        }

    /**
     * Synthesizes natural professor speech via ElevenLabs Free Tier (hard-capped at 10,000 chars/month
     * on the Cloudflare Worker). Returns fallbackToDeviceTts=true whenever disabled, exhausted, or unconfigured.
     */
    suspend fun synthesizeElevenLabsTts(text: String): ElevenLabsTtsResult =
        withContext(Dispatchers.IO) {
            val clean = text.replace(Regex("\\s+"), " ").trim().take(1_000)
            if (clean.isBlank()) {
                return@withContext ElevenLabsTtsResult(ok = false, fallbackToDeviceTts = true, reason = "Empty text.")
            }
            var conn: HttpURLConnection? = null
            try {
                val payload = JSONObject().apply { put("text", clean) }
                conn = (URL("${backendBaseUrl()}/ai/tts").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8_000
                    readTimeout = 14_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val contentType = conn.contentType.orEmpty().lowercase()
                if (code == 200 && contentType.contains("audio/")) {
                    val bytes = conn.inputStream.readBytes()
                    val left = conn.getHeaderField("X-ElevenLabs-Remaining-Chars")?.toIntOrNull() ?: 0
                    return@withContext ElevenLabsTtsResult(
                        ok = bytes.isNotEmpty(),
                        audioBytes = bytes,
                        fallbackToDeviceTts = bytes.isEmpty(),
                        remainingChars = left,
                    )
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                ElevenLabsTtsResult(
                    ok = false,
                    fallbackToDeviceTts = true,
                    reason = json?.optString("reason").orEmpty().ifBlank { "Using free device voice." },
                    remainingChars = json?.optInt("remainingChars", 0) ?: 0,
                )
            } catch (e: Exception) {
                ElevenLabsTtsResult(
                    ok = false,
                    fallbackToDeviceTts = true,
                    reason = e.localizedMessage ?: "Network unavailable — using free device voice.",
                )
            } finally {
                conn?.disconnect()
            }
        }
}
