package com.example.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.example.admin.RemoteAppConfig
import com.example.util.isStreamOrSerializationError
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LabWorkflowStep(
    val stepTitle: String,
    val visualCue: String,
    val explanation: String,
    val metricTag: String,
)

data class LabLayerItem(
    val name: String,
    val role: String,
    val colorHint: String, // "red", "blue", "green", "amber", "purple", "teal"
)

data class LabQuickMcq(
    val question: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctOption: String,
    val explanation: String,
)

data class GeneratedLabSimulation(
    val title: String,
    val ncertRef: String,
    val corePrinciple: String,
    val modelLayers: List<LabLayerItem>,
    val workflowSteps: List<LabWorkflowStep>,
    val sliderLabel: String,
    val sliderLowEffect: String,
    val sliderMidEffect: String,
    val sliderHighEffect: String,
    val neetTraps: List<String>,
    val quickMcq: LabQuickMcq,
)

sealed interface VirtualLabAiResult {
    data class Success(
        val simulation: GeneratedLabSimulation,
        val usedToday: Int,
        val dailyLimit: Int,
    ) : VirtualLabAiResult

    data class LimitReached(
        val usedToday: Int,
        val dailyLimit: Int,
    ) : VirtualLabAiResult

    data object PausedByAdmin : VirtualLabAiResult

    data class Error(val message: String) : VirtualLabAiResult
}

/**
 * Generates interactive topic-specific NEET Virtual Lab workflows & 3D/2D layer guides
 * via Firebase AI Logic (Gemini free tier, zero hardcoded API keys) with daily quota guard.
 */
object VirtualLabAiEngine {
    private const val TAG = "VirtualLabAiEngine"
    private const val PREFS_NAME = "prof_neet_virtual_lab_quota"
    private const val KEY_DAY = "quota_day"
    private const val KEY_COUNT = "quota_count"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val labSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short vivid lab simulation title"),
            "ncertRef" to Schema.string(description = "Exact NCERT Class & Chapter reference"),
            "corePrinciple" to Schema.string(description = "Simple first-principles explanation of how the phenomenon/model works"),
            "modelLayers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Structural layer or part name"),
                        "role" to Schema.string(description = "Exact function or property in NEET"),
                        "colorHint" to Schema.enumeration(
                            values = listOf("red", "blue", "green", "amber", "purple", "teal"),
                            description = "Visual accent hue for 3D layer card",
                        ),
                    )
                ),
                description = "4 to 5 structural 2D/3D layers/components from outside to inside or start to end",
            ),
            "workflowSteps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepTitle" to Schema.string(description = "Step title (3-6 words)"),
                        "visualCue" to Schema.string(description = "Short emoji/label of what happens visually"),
                        "explanation" to Schema.string(description = "Clear animated step explanation"),
                        "metricTag" to Schema.string(description = "Key value, enzyme, formula or voltage tag"),
                    )
                ),
                description = "4 to 6 sequential animated experiment/process workflow steps",
            ),
            "sliderLabel" to Schema.string(description = "Interactive variable to tune, e.g., Temperature, pH, Voltage, Frequency"),
            "sliderLowEffect" to Schema.string(description = "What happens when the variable is LOW"),
            "sliderMidEffect" to Schema.string(description = "What happens at OPTIMAL/MEDIUM level"),
            "sliderHighEffect" to Schema.string(description = "What happens when the variable is HIGH"),
            "neetTraps" to Schema.array(
                items = Schema.string(description = "Classic NEET examiner trap or exception"),
                description = "2 to 3 high-yield traps",
            ),
            "quickMcq" to Schema.obj(
                properties = mapOf(
                    "question" to Schema.string(),
                    "optionA" to Schema.string(),
                    "optionB" to Schema.string(),
                    "optionC" to Schema.string(),
                    "optionD" to Schema.string(),
                    "correctOption" to Schema.enumeration(values = listOf("A", "B", "C", "D")),
                    "explanation" to Schema.string(),
                )
            ),
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You are Prof. NEET, an interactive 3D Virtual Lab designer for NEET-UG. " +
                        "Design accurate, visually vivid, step-by-step animated experiments and layered structural " +
                        "models strictly aligned to NCERT Class 11 & 12."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = labSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val primaryModel by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun getUsedToday(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDay = prefs.getString(KEY_DAY, "")
        return if (savedDay == todayKey()) prefs.getInt(KEY_COUNT, 0) else 0
    }

    private fun incrementUsage(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = todayKey()
        val prev = if (prefs.getString(KEY_DAY, "") == today) prefs.getInt(KEY_COUNT, 0) else 0
        val next = prev + 1
        prefs.edit {
            putString(KEY_DAY, today)
            putInt(KEY_COUNT, next)
        }
        return next
    }

    suspend fun generateSimulation(
        context: Context,
        subject: NeetSubject,
        classLevel: Int,
        chapterTitle: String,
        topic: String,
        isHindi: Boolean,
        remoteConfig: RemoteAppConfig,
    ): VirtualLabAiResult {
        if (!remoteConfig.features.aiVirtualLab || !remoteConfig.features.geminiDirect) {
            return VirtualLabAiResult.PausedByAdmin
        }
        val limit = remoteConfig.aiVirtualLabDailyFreeLimit
        val used = getUsedToday(context)
        if (limit <= 0 || used >= limit) {
            return VirtualLabAiResult.LimitReached(usedToday = used, dailyLimit = limit)
        }

        val langInstruction = if (isHindi) {
            "Write explanations, workflow steps, traps, and slider effects in simple Hindi (Devanagari). Keep scientific formulas, units, and standard terms accurate."
        } else {
            "Write clearly in crisp English (easy beginner-friendly NEET explanation)."
        }

        val prompt = """
Design an interactive Virtual Lab simulation & layered 2D/3D structure guide for:
Subject: ${subject.label} (Class $classLevel)
Chapter: $chapterTitle
Topic / Concept: ${topic.ifBlank { chapterTitle }}
$langInstruction
Include 4-5 structural layers, 5 animated workflow steps with exact metrics/enzymes/formulas, 1 interactive slider variable (Low/Optimal/High states), 2-3 NEET examiner traps, and 1 quick-check MCQ.
""".trimIndent()

        return try {
            val jsonText = runWithFallback(prompt)
            if (jsonText.isBlank()) {
                return VirtualLabAiResult.Error("AI returned an empty simulation. Please retry.")
            }
            val parsed = parseSimulation(JSONObject(jsonText))
            val newUsed = incrementUsage(context)
            VirtualLabAiResult.Success(parsed, newUsed, limit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            Log.w(TAG, "Gemini quota hit", e)
            VirtualLabAiResult.LimitReached(usedToday = limit, dailyLimit = limit)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Virtual lab AI timed out", e)
            VirtualLabAiResult.Error("AI Lab took too long. Check internet and retry.")
        } catch (e: Exception) {
            Log.e(TAG, "Virtual lab AI failed", e)
            val msg = e.message.orEmpty().lowercase()
            if ("quota" in msg || "429" in msg || "resource_exhausted" in msg) {
                VirtualLabAiResult.LimitReached(usedToday = limit, dailyLimit = limit)
            } else {
                VirtualLabAiResult.Error(e.localizedMessage ?: "Could not generate interactive lab.")
            }
        }
    }

    private suspend fun runWithFallback(prompt: String): String {
        suspend fun fetch(model: GenerativeModel): String {
            return try {
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                val streamed = buf.toString()
                if (streamed.isNotBlank()) streamed else model.generateContent(prompt).text.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isStreamOrSerializationError(e)) throw e
                Log.w(TAG, "Stream error in VirtualLab AI; retrying unary", e)
                model.generateContent(prompt).text.orEmpty()
            }
        }

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { fetch(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) { fetch(fallbackModel) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isTransient = e is RequestTimeoutException || e is QuotaExceededException ||
                (e is ServerException && ("503" in e.message.orEmpty() || "429" in e.message.orEmpty() || "unavailable" in e.message.orEmpty().lowercase()))
            if (!isTransient) throw e
            withTimeout(FALLBACK_TIMEOUT_MS) { fetch(fallbackModel) }
        }
    }

    private fun parseSimulation(obj: JSONObject): GeneratedLabSimulation {
        val layersArr = obj.optJSONArray("modelLayers") ?: JSONArray()
        val layers = (0 until layersArr.length()).mapNotNull { i ->
            val o = layersArr.optJSONObject(i) ?: return@mapNotNull null
            LabLayerItem(
                name = o.optString("name", "Layer ${i + 1}"),
                role = o.optString("role"),
                colorHint = o.optString("colorHint", "teal"),
            )
        }

        val stepsArr = obj.optJSONArray("workflowSteps") ?: JSONArray()
        val steps = (0 until stepsArr.length()).mapNotNull { i ->
            val o = stepsArr.optJSONObject(i) ?: return@mapNotNull null
            LabWorkflowStep(
                stepTitle = o.optString("stepTitle", "Step ${i + 1}"),
                visualCue = o.optString("visualCue", "▶"),
                explanation = o.optString("explanation"),
                metricTag = o.optString("metricTag"),
            )
        }

        val trapsArr = obj.optJSONArray("neetTraps") ?: JSONArray()
        val traps = (0 until trapsArr.length()).mapNotNull { i ->
            trapsArr.optString(i).trim().takeIf { it.isNotBlank() }
        }

        val mcqObj = obj.optJSONObject("quickMcq") ?: JSONObject()
        return GeneratedLabSimulation(
            title = obj.optString("title", "Interactive Simulation"),
            ncertRef = obj.optString("ncertRef", "NCERT Class 11–12"),
            corePrinciple = obj.optString("corePrinciple"),
            modelLayers = layers,
            workflowSteps = steps,
            sliderLabel = obj.optString("sliderLabel", "Intensity"),
            sliderLowEffect = obj.optString("sliderLowEffect"),
            sliderMidEffect = obj.optString("sliderMidEffect"),
            sliderHighEffect = obj.optString("sliderHighEffect"),
            neetTraps = traps,
            quickMcq = LabQuickMcq(
                question = mcqObj.optString("question"),
                optionA = mcqObj.optString("optionA"),
                optionB = mcqObj.optString("optionB"),
                optionC = mcqObj.optString("optionC"),
                optionD = mcqObj.optString("optionD"),
                correctOption = mcqObj.optString("correctOption", "A").trim().uppercase().take(1),
                explanation = mcqObj.optString("explanation"),
            ),
        )
    }
}
