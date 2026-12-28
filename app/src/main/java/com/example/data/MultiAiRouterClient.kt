package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.example.admin.AdminMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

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
        try {
            val payload = JSONObject().apply {
                put("taskType", taskKind.apiCode)
                put("prompt", prompt.take(7800))
                put("language", language.name)
                put("requireJson", requireJson)
                put("verifySecondModel", verifySecondModel)
                put("appVersion", BuildConfig.VERSION_NAME)
                if (userEmail.isNotBlank()) put("userEmail", userEmail)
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
}
