package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.min

data class BulkTestProgress(
    val generatedCount: Int,
    val totalRequested: Int,
    val currentBatch: Int,
    val totalBatches: Int,
    val activeEngine: String,
    val partialQuestions: List<CustomTopicQuestion>,
)

data class BulkTestGenerationResult(
    val questions: List<CustomTopicQuestion>,
    val engineSummary: String,
    val errorMessage: String = "",
)

object CustomTopicTestGenerator {
    private const val BATCH_SIZE = 10
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

    suspend fun generateBulkTest(
        subject: NeetSubject,
        classLevelFilter: Int,
        chapterTitle: String,
        microTopic: String,
        totalQuestions: Int,
        difficulty: TopicTestDifficulty,
        selectedAngles: List<TopicTestAngle>,
        language: TeachingLanguage,
        onProgress: (BulkTestProgress) -> Unit,
    ): BulkTestGenerationResult {
        val targetCount = totalQuestions.coerceIn(5, 50)
        val angles = selectedAngles.ifEmpty { TopicTestAngle.entries.toList() }
        val totalBatches = ceil(targetCount / BATCH_SIZE.toDouble()).toInt()
        val collected = mutableListOf<CustomTopicQuestion>()
        val seenStems = mutableSetOf<String>()
        val enginesUsed = linkedSetOf<String>()
        var lastError = ""

        for (batchIdx in 0 until totalBatches) {
            currentCoroutineContext().ensureActive()
            val remaining = targetCount - collected.size
            if (remaining <= 0) break
            val batchCount = min(BATCH_SIZE, remaining)

            val batchAngles = (0 until batchCount).map { slot ->
                angles[(batchIdx * BATCH_SIZE + slot) % angles.size]
            }

            onProgress(
                BulkTestProgress(
                    generatedCount = collected.size,
                    totalRequested = targetCount,
                    currentBatch = batchIdx + 1,
                    totalBatches = totalBatches,
                    activeEngine = enginesUsed.lastOrNull() ?: "Free AI Router / Gemini",
                    partialQuestions = collected.toList(),
                )
            )

            val prompt = buildBatchPrompt(
                subject = subject,
                classLevelFilter = classLevelFilter,
                chapterTitle = chapterTitle,
                microTopic = microTopic,
                batchNumber = batchIdx + 1,
                totalBatches = totalBatches,
                batchCount = batchCount,
                batchAngles = batchAngles,
                difficulty = difficulty,
                language = language,
                avoidStems = collected.takeLast(24).map { it.questionText.take(90) },
            )

            val taskKind = when (subject) {
                NeetSubject.PHYSICS -> AiTaskKind.PHYSICS_NUMERICAL
                NeetSubject.CHEMISTRY -> AiTaskKind.CHEMISTRY_REACTION
                else -> AiTaskKind.BIOLOGY_NCERT
            }

            val rawPair = fetchBatchJson(taskKind, prompt, language)
            if (rawPair.first.isBlank()) {
                lastError = rawPair.second
                // Retry once more cleanly with fallback message only if nothing yet
                if (collected.isEmpty() && batchIdx == 0) {
                    continue
                }
                continue
            }
            val parsed = parseQuestionsFromRaw(
                raw = rawPair.first,
                defaultDifficulty = difficulty,
                expectedAngles = batchAngles,
                fallbackTopic = microTopic.ifBlank { chapterTitle },
            )
            if (parsed.isNotEmpty()) {
                enginesUsed += rawPair.second
            }
            for (q in parsed) {
                val stemKey = q.questionText.lowercase().replace(Regex("\\s+"), " ").trim().take(120)
                if (stemKey.length < 12 || !seenStems.add(stemKey)) continue
                collected += q.copy(index = collected.size)
                if (collected.size >= targetCount) break
            }

            onProgress(
                BulkTestProgress(
                    generatedCount = collected.size,
                    totalRequested = targetCount,
                    currentBatch = batchIdx + 1,
                    totalBatches = totalBatches,
                    activeEngine = enginesUsed.lastOrNull() ?: "Gemini Free",
                    partialQuestions = collected.toList(),
                )
            )
        }

        // One top-up pass if deduplication left us short by a few questions
        if (collected.size in 1 until targetCount) {
            currentCoroutineContext().ensureActive()
            val shortfall = min(BATCH_SIZE, targetCount - collected.size)
            val fillAngles = (0 until shortfall).map { angles[(collected.size + it) % angles.size] }
            val topUpPrompt = buildBatchPrompt(
                subject = subject,
                classLevelFilter = classLevelFilter,
                chapterTitle = chapterTitle,
                microTopic = microTopic,
                batchNumber = totalBatches + 1,
                totalBatches = totalBatches + 1,
                batchCount = shortfall,
                batchAngles = fillAngles,
                difficulty = difficulty,
                language = language,
                avoidStems = collected.takeLast(30).map { it.questionText.take(90) },
            )
            val taskKind = when (subject) {
                NeetSubject.PHYSICS -> AiTaskKind.PHYSICS_NUMERICAL
                NeetSubject.CHEMISTRY -> AiTaskKind.CHEMISTRY_REACTION
                else -> AiTaskKind.BIOLOGY_NCERT
            }
            val topUpRaw = fetchBatchJson(taskKind, topUpPrompt, language)
            if (topUpRaw.first.isNotBlank()) {
                enginesUsed += topUpRaw.second
                val extra = parseQuestionsFromRaw(
                    raw = topUpRaw.first,
                    defaultDifficulty = difficulty,
                    expectedAngles = fillAngles,
                    fallbackTopic = microTopic.ifBlank { chapterTitle },
                )
                for (q in extra) {
                    val stemKey = q.questionText.lowercase().replace(Regex("\\s+"), " ").trim().take(120)
                    if (stemKey.length < 12 || !seenStems.add(stemKey)) continue
                    collected += q.copy(index = collected.size)
                    if (collected.size >= targetCount) break
                }
            }
        }

        return BulkTestGenerationResult(
            questions = collected,
            engineSummary = if (enginesUsed.isEmpty()) "None" else enginesUsed.joinToString(" + "),
            errorMessage = if (collected.isEmpty()) {
                lastError.ifBlank { "Unable to generate questions right now. Check internet or try a smaller count." }
            } else "",
        )
    }

    private suspend fun fetchBatchJson(
        taskKind: AiTaskKind,
        prompt: String,
        language: TeachingLanguage,
    ): Pair<String, String> {
        // 1. Try Server Free Multi-AI Router first (Groq / OpenRouter / SambaNova / etc.)
        val serverRes = runCatching {
            MultiAiRouterClient.tryRouteViaServerFree(
                taskKind = taskKind,
                prompt = prompt,
                language = language,
                requireJson = true,
                verifySecondModel = false,
            )
        }.getOrNull()
        if (serverRes != null && serverRes.ok && serverRes.text.contains("{")) {
            val label = "${serverRes.provider}:${serverRes.model}".trim(':')
            return serverRes.text to label
        }

        // 2. Fallback to Firebase AI Logic (PRIMARY_MODEL -> FALLBACK_MODEL)
        val systemInstruction = content {
            text(
                "You are an elite NEET-UG & AIIMS exam paper setter. " +
                    "Return ONLY a valid JSON object matching {\"questions\":[...]} with no markdown commentary outside JSON. " +
                    "Double-check every formula, sign, unit, exception, and correct option index (0..3) before responding. " +
                    "Never invent fake NCERT page numbers."
            )
        }
        val models = listOf(
            PRIMARY_MODEL to ThinkingLevel.LOW,
            FALLBACK_MODEL to ThinkingLevel.MINIMAL,
        )
        var lastErr = serverRes?.fallbackMessage.orEmpty()
        for ((modelName, thinking) in models) {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = modelName,
                    systemInstruction = systemInstruction,
                    generationConfig = generationConfig {
                        temperature = 0.55f
                        maxOutputTokens = 8192
                        responseMimeType = "application/json"
                        thinkingConfig = thinkingConfig { thinkingLevel = thinking }
                    },
                )
                val response = model.generateContent(prompt)
                val text = response.text.orEmpty().trim()
                if (text.contains("{")) {
                    return text to modelName
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = e.message ?: e.javaClass.simpleName
            }
        }
        return "" to lastErr
    }

    private fun buildBatchPrompt(
        subject: NeetSubject,
        classLevelFilter: Int,
        chapterTitle: String,
        microTopic: String,
        batchNumber: Int,
        totalBatches: Int,
        batchCount: Int,
        batchAngles: List<TopicTestAngle>,
        difficulty: TopicTestDifficulty,
        language: TeachingLanguage,
        avoidStems: List<String>,
    ): String {
        val subjText = if (subject == NeetSubject.GENERAL) "Physics, Chemistry & Biology (balanced)" else subject.label
        val classText = when (classLevelFilter) {
            11 -> "Class 11 NCERT"
            12 -> "Class 12 NCERT"
            else -> "Class 11 & 12 NCERT"
        }
        val scopeText = buildString {
            append("Subject: $subjText | Class: $classText")
            if (chapterTitle.isNotBlank()) append(" | Chapter: $chapterTitle")
            if (microTopic.isNotBlank()) append(" | Micro-Topic Focus: $microTopic")
        }
        val langRule = when (language) {
            TeachingLanguage.HINDI ->
                "Write questionText, options, explanation, trapNote, and shortcut in simple clear Hindi (Devanagari). Keep chemical formulas, math symbols, units, and scientific terms accurate."
            TeachingLanguage.HINGLISH ->
                "Write questionText and options in crisp exam-standard English. Write explanation, trapNote, and shortcut in easy Hinglish."
            TeachingLanguage.ENGLISH ->
                "Write everything in crisp, unambiguous exam-standard English."
        }
        val anglePlan = batchAngles.mapIndexed { i, ang ->
            "Q${i + 1}: ${ang.name} (${ang.promptGuide})"
        }.joinToString("\n")
        val avoidBlock = if (avoidStems.isEmpty()) {
            ""
        } else {
            "\nDo NOT repeat or paraphrase any of these already-generated questions:\n" +
                avoidStems.joinToString("\n") { "- $it" }
        }

        return """
Create EXACTLY $batchCount UNIQUE, deeply tested NEET-UG MCQs (Batch $batchNumber of $totalBatches).
$scopeText
Difficulty: ${difficulty.label} — ${difficulty.promptInstruction}
Language rule: $langRule

Attack this topic from DIFFERENT angles so every corner of the concept is verified:
$anglePlan
$avoidBlock

Return STRICT JSON ONLY with this exact schema (no trailing commas, no markdown):
{
  "questions": [
    {
      "questionText": "full question stem",
      "options": ["option A", "option B", "option C", "option D"],
      "correctIndex": 0,
      "angle": "CONCEPT_WHY | ASSERTION_REASON | STATEMENT_1_2 | CHOOSE_INCORRECT | NUMERICAL_GRAPH | MATCH_COLUMN | CLINICAL_APPLIED",
      "explanation": "clear step-by-step reason why correctIndex is right AND why the main distractor fails",
      "trapNote": "the exact examiner trap or NCERT exception tested here",
      "shortcut": "fast 10-second elimination or solving trick",
      "ncertRef": "Class & chapter name only (never fake page numbers)",
      "subTopic": "exact narrow micro-topic tested"
    }
  ]
}
Verify math, signs, SI units, balanced equations, and NCERT facts before outputting. Ensure options has length 4 and correctIndex is 0, 1, 2, or 3.
""".trimIndent()
    }

    private fun parseQuestionsFromRaw(
        raw: String,
        defaultDifficulty: TopicTestDifficulty,
        expectedAngles: List<TopicTestAngle>,
        fallbackTopic: String,
    ): List<CustomTopicQuestion> {
        val cleaned = raw
            .replace(Regex("^```json\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^```\\s*"), "")
            .replace(Regex("```\\s*$"), "")
            .trim()

        val jsonArr: JSONArray? = runCatching {
            val startObj = cleaned.indexOf('{')
            val endObj = cleaned.lastIndexOf('}')
            if (startObj >= 0 && endObj > startObj) {
                JSONObject(cleaned.substring(startObj, endObj + 1)).optJSONArray("questions")
            } else null
        }.getOrNull() ?: runCatching {
            val startArr = cleaned.indexOf('[')
            val endArr = cleaned.lastIndexOf(']')
            if (startArr >= 0 && endArr > startArr) {
                JSONArray(cleaned.substring(startArr, endArr + 1))
            } else null
        }.getOrNull()

        if (jsonArr == null) return emptyList()

        return buildList {
            for (i in 0 until jsonArr.length()) {
                val obj = jsonArr.optJSONObject(i) ?: continue
                val qText = obj.optString("questionText").trim()
                val optArr = obj.optJSONArray("options") ?: continue
                if (qText.length < 10 || optArr.length() < 4) continue
                val opts = (0 until 4).map { idx ->
                    optArr.optString(idx)
                        .trim()
                        .removePrefix("${listOf("A", "B", "C", "D")[idx]}) ")
                        .removePrefix("${listOf("A", "B", "C", "D")[idx]}. ")
                        .removePrefix("(${listOf("a", "b", "c", "d")[idx]}) ")
                        .trim()
                }
                if (opts.any { it.isBlank() }) continue
                val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, 3)
                val rawAngle = obj.optString("angle").trim().uppercase()
                val parsedAngle = TopicTestAngle.entries.firstOrNull { it.name == rawAngle }
                    ?: expectedAngles.getOrElse(i) { TopicTestAngle.CONCEPT_WHY }

                add(
                    CustomTopicQuestion(
                        id = UUID.randomUUID().toString(),
                        index = i,
                        questionText = qText,
                        options = opts,
                        correctIndex = correctIdx,
                        angle = parsedAngle,
                        difficulty = defaultDifficulty,
                        explanation = obj.optString("explanation").trim(),
                        trapNote = obj.optString("trapNote").trim(),
                        shortcut = obj.optString("shortcut").trim(),
                        ncertRef = obj.optString("ncertRef").trim(),
                        subTopic = obj.optString("subTopic").trim().ifBlank { fallbackTopic },
                    )
                )
            }
        }
    }
}
