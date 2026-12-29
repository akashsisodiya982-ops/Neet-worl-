package com.example.data

import android.util.Log
import com.example.util.isStreamOrSerializationError
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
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

private const val ENGINE_TAG = "PdfIntelligence"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L

private val ENGINE_SYSTEM_PROMPT = """
You are the "Prof. NEET" PDF Concept Intelligence Engine — a sharp, calm senior NEET-UG professor (Physics, Chemistry, Biology, NCERT Class 11 & 12).
Your job is to analyze the numbered lines extracted locally from a student's textbook page, identify exact paragraph and concept boundaries (where each concept starts and ends), explain each concept deeply in simple student-friendly language with relatable examples and NEET traps, and ask 1 crisp conceptual check question (post-question) after each block.
Never repeat filler greetings like "Hello bacche", "Namaste", "Welcome", or "Aaj hum padhenge". Keep spoken scripts smooth, natural, and completely free of markdown symbols.
""".trimIndent()

/**
 * Analyzes locally OCR-extracted NCERT PDF page lines into structured concept/paragraph blocks
 * with exact start/end line ranges, deep explanations, examples, NEET traps, and interactive
 * post-questions. Keeps PDF text extraction strictly on-device to avoid RECITATION blocks.
 */
class PdfIntelligenceEngine {

    private val pageAnalysisSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguageName" to Schema.string(description = "Language used in all explanations (e.g., Hindi, Hinglish, English, Marathi, Tamil)"),
            "detectedBcp47Tag" to Schema.string(description = "BCP-47 TTS locale tag matching detectedLanguageName (e.g., hi-IN, en-IN, mr-IN, ta-IN)"),
            "pageSummary" to Schema.string(description = "Concise 1-2 sentence overview of what this page teaches"),
            "segments" to Schema.array(
                description = "Ordered sequential concept/paragraph blocks covering ALL input lines from index 0 to the last index without gaps or overlaps",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short clear 2-6 word concept title"),
                        "startLineIndex" to Schema.integer(description = "0-based inclusive index where this paragraph/concept starts"),
                        "endLineIndex" to Schema.integer(description = "0-based inclusive index where this paragraph/concept ends"),
                        "summary" to Schema.string(description = "Simple clear meaning of this paragraph in the target language"),
                        "deepConcept" to Schema.string(description = "Deep first-principles explanation connecting the paragraph ideas"),
                        "example" to Schema.string(description = "Simple real-life analogy or NEET exam example"),
                        "trapNote" to Schema.string(description = "Specific NEET examiner trap or common misconception in this block"),
                        "shortcut" to Schema.string(description = "10-second recall trick or mnemonic"),
                        "spokenScript" to Schema.string(description = "Natural, calm, zero-greeting spoken explanation for TTS (NO markdown, NO repeated greetings, NO copying original English lines verbatim)"),
                        "postQuestion" to Schema.string(description = "1 sharp, concise conceptual check question to test understanding of this concept block before moving to the next"),
                        "postAnswer" to Schema.string(description = "Clear verified short answer with 1-sentence reason"),
                    )
                )
            ),
        )
    )

    private val postFeedbackSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguageName" to Schema.string(description = "Language used for feedback"),
            "detectedBcp47Tag" to Schema.string(description = "BCP-47 locale tag for TTS"),
            "isCorrect" to Schema.boolean(description = "True if the student's answer is scientifically correct"),
            "verdict" to Schema.string(description = "Short 1-3 word verdict like 'Exact right!', 'Almost there', or 'Quick fix'"),
            "feedback" to Schema.string(description = "Clear, encouraging, accurate explanation showing why the answer is right or how to fix it"),
            "spokenFeedback" to Schema.string(description = "Natural spoken feedback (2-4 crisp sentences, NO markdown, NO greeting filler)"),
        )
    )

    private fun buildModel(schema: Schema, maxTokens: Int, modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(ENGINE_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val primaryAnalysisModel by lazy { buildModel(pageAnalysisSchema, 8192, PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackAnalysisModel by lazy { buildModel(pageAnalysisSchema, 8192, FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val primaryFeedbackModel by lazy { buildModel(postFeedbackSchema, 4096, PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackFeedbackModel by lazy { buildModel(postFeedbackSchema, 4096, FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun analyzePageStructure(
        chapterTitle: String,
        pageNumber: Int,
        lines: List<String>,
        targetLanguage: ReaderVoiceLanguage,
        settings: ProfessorVoiceSettings,
    ): PdfPageAnalysis {
        if (lines.isEmpty()) {
            return PdfPageAnalysis(
                pageNumber = pageNumber,
                pageSummary = "No readable lines found on this page.",
                segments = emptyList(),
                languageName = targetLanguage.displayName,
                bcp47Tag = targetLanguage.bcp47Tag,
            )
        }

        val maxLines = lines.take(40) // Guard token budget while covering full typical NCERT pages
        val numbered = maxLines.mapIndexed { idx, line -> "[$idx] $line" }.joinToString("\n")
        val antiGreeting = if (settings.avoidGreetings) {
            "STRICT RULE: Do NOT start any spokenScript or summary with greetings/fillers like 'Hello bacche', 'Namaste', 'Welcome', 'Aaj hum padhenge', 'Is paragraph mein hum'. Jump straight into the meaning and concept."
        } else {
            "Keep openings natural and varied."
        }
        val customRule = if (settings.customInstruction.isNotBlank()) {
            "\nSTUDENT'S CUSTOM AI INSTRUCTION (FOLLOW STRICTLY):\n${settings.customInstruction}\n"
        } else {
            ""
        }

        val languageLockRule = if (settings.lockLanguage) {
            "\nSTRICT LOCKED MEDIUM: ALWAYS write `pageSummary`, every `title`, `summary`, `deepConcept`, `example`, `trapNote`, `shortcut`, `spokenScript`, `postQuestion`, and `postAnswer` strictly in ${targetLanguage.displayName} (${targetLanguage.bcp47Tag}), EVEN IF the PDF lines are in another language. Set detectedLanguageName=\"${targetLanguage.displayName}\" and detectedBcp47Tag=\"${targetLanguage.bcp47Tag}\".\n"
        } else {
            ""
        }

        val prompt = """
Analyze this NCERT textbook page for: $chapterTitle (Page $pageNumber)
Total numbered lines: ${maxLines.size} (indices 0 to ${maxLines.lastIndex}).

Numbered page lines:
$numbered

Target language: ${targetLanguage.displayName} (BCP-47: ${targetLanguage.bcp47Tag})
Style instruction: ${targetLanguage.instructionHint}
Explanation depth for spokenScript: ${settings.explanationDepth.sentenceHint}
$languageLockRule
$antiGreeting
$customRule

GROUPING & BOUNDARY RULES:
1. Group the lines into 2 to 6 logical, sequential **concept/paragraph blocks** covering EVERY line index from 0 to ${maxLines.lastIndex} with NO gaps and NO overlaps.
   - Segment 0 starts at index 0.
   - Each next segment starts at previous endLineIndex + 1.
   - Last segment ends at index ${maxLines.lastIndex}.
2. Give each block a sharp `title` showing what concept begins there.
3. Because the app will READ the original paragraph aloud FIRST before speaking your `spokenScript`, do NOT copy the original English text into `spokenScript` — jump straight into simple meaning, deep concept, example, and exam trap in ${targetLanguage.displayName}.
4. For EVERY block, write 1 crisp NEET-style `postQuestion` that checks whether the student truly understood that paragraph, plus its verified short `postAnswer`.
5. Use completely original paraphrased wording in all explanation fields.
""".trimIndent()

        val jsonText = try {
            runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
                collectStream(model, prompt)
            }
        } catch (e: Exception) {
            if (!isRecitationFailure(e)) {
                Log.w(ENGINE_TAG, "Page analysis failed; falling back to local grouping", e)
                return buildFallbackAnalysis(pageNumber, lines, targetLanguage)
            }
            Log.w(ENGINE_TAG, "Page analysis hit RECITATION; retrying with brief paraphrase instruction", e)
            val safePrompt = prompt + "\n\nCRITICAL: Never repeat textbook phrases verbatim. Write all explanations and questions in completely fresh teacher words."
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallbackAnalysisModel, safePrompt) }
            } catch (_: Exception) {
                return buildFallbackAnalysis(pageNumber, lines, targetLanguage)
            }
        }

        if (jsonText.isBlank()) return buildFallbackAnalysis(pageNumber, lines, targetLanguage)
        return runCatching {
            val obj = JSONObject(jsonText)
            val langName = obj.optString("detectedLanguageName", targetLanguage.displayName)
                .ifBlank { targetLanguage.displayName }
            val langTag = obj.optString("detectedBcp47Tag", targetLanguage.bcp47Tag)
                .ifBlank { targetLanguage.bcp47Tag }
            val pageSummary = obj.optString("pageSummary", "Concept breakdown for page $pageNumber.")
            val arr = obj.optJSONArray("segments") ?: JSONArray()

            val parsedSegments = mutableListOf<PdfConceptSegment>()
            var cursor = 0
            for (i in 0 until arr.length()) {
                if (cursor > lines.lastIndex) break
                val item = arr.optJSONObject(i) ?: continue
                val start = cursor
                val rawEnd = item.optInt("endLineIndex", start)
                val end = if (i == arr.length() - 1) {
                    lines.lastIndex
                } else {
                    rawEnd.coerceIn(start, lines.lastIndex)
                }
                val slice = lines.subList(start, end + 1)
                parsedSegments.add(
                    PdfConceptSegment(
                        index = parsedSegments.size,
                        title = item.optString("title", "Concept ${parsedSegments.size + 1}").ifBlank { "Concept ${parsedSegments.size + 1}" },
                        startLineIndex = start,
                        endLineIndex = end,
                        lines = slice,
                        summary = item.optString("summary", ""),
                        deepConcept = item.optString("deepConcept", ""),
                        example = item.optString("example", ""),
                        trapNote = item.optString("trapNote", ""),
                        shortcut = item.optString("shortcut", ""),
                        spokenScript = item.optString("spokenScript", item.optString("summary", "")),
                        postQuestion = item.optString("postQuestion", ""),
                        postAnswer = item.optString("postAnswer", ""),
                        detectedLanguageName = langName,
                        detectedBcp47Tag = langTag,
                    )
                )
                cursor = end + 1
            }

            if (parsedSegments.isEmpty()) {
                buildFallbackAnalysis(pageNumber, lines, targetLanguage)
            } else {
                PdfPageAnalysis(
                    pageNumber = pageNumber,
                    pageSummary = pageSummary,
                    segments = parsedSegments,
                    languageName = langName,
                    bcp47Tag = langTag,
                )
            }
        }.getOrElse { e ->
            Log.w(ENGINE_TAG, "Failed to parse analysis JSON; using fallback grouping", e)
            buildFallbackAnalysis(pageNumber, lines, targetLanguage)
        }
    }

    suspend fun evaluatePostQuestion(
        chapterTitle: String,
        segment: PdfConceptSegment,
        studentAnswer: String,
        targetLanguage: ReaderVoiceLanguage,
        settings: ProfessorVoiceSettings,
    ): PostQuestionFeedback {
        val antiGreeting = if (settings.avoidGreetings) {
            "Do NOT start with greetings like 'Hello', 'Namaste', or 'Beta'. Jump straight to evaluating the student's answer."
        } else {
            ""
        }
        val evalLangRule = if (settings.lockLanguage) {
            "STRICT LOCKED MEDIUM: ALWAYS write `verdict`, `feedback`, and `spokenFeedback` in ${targetLanguage.displayName} (${targetLanguage.bcp47Tag}) and report that exact language."
        } else {
            "If the student explicitly asks in another language or requests switching language (e.g. \"Hindi mein batao\"), respond in that language and report its exact `detectedLanguageName` and `detectedBcp47Tag`."
        }

        val prompt = """
Chapter: $chapterTitle
Concept Block: ${segment.title} (${segment.lineRangeLabel})
Concept Summary: ${segment.summary}
Check Question Asked: "${segment.postQuestion}"
Expected Answer: "${segment.postAnswer}"
Student's Answer: "$studentAnswer"

Preferred language: ${targetLanguage.displayName} (BCP-47: ${targetLanguage.bcp47Tag})
Language style: ${targetLanguage.instructionHint}
$antiGreeting
$evalLangRule

Evaluate accurately and kindly:
- Mark `isCorrect` = true if conceptually correct (even if phrased differently).
- Give a crisp 1-3 word `verdict`.
- Explain simply in `feedback` and write a smooth 2-4 sentence `spokenFeedback` (zero markdown).
""".trimIndent()

        val jsonText = try {
            runWithFallback(primaryFeedbackModel, fallbackFeedbackModel) { model ->
                collectStream(model, prompt)
            }
        } catch (e: Exception) {
            if (!isRecitationFailure(e)) throw e
            val safePrompt = prompt + "\nUse fresh, original teacher phrasing only."
            withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallbackFeedbackModel, safePrompt) }
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Could not evaluate your answer. Please retry.")
        }
        val obj = JSONObject(jsonText)
        return PostQuestionFeedback(
            conceptIndex = segment.index,
            studentAnswer = studentAnswer,
            isCorrect = obj.optBoolean("isCorrect", false),
            verdict = obj.optString("verdict", "Checked"),
            feedback = obj.optString("feedback", segment.postAnswer),
            spokenFeedback = obj.optString("spokenFeedback", obj.optString("feedback", segment.postAnswer)),
            detectedLanguageName = obj.optString("detectedLanguageName", targetLanguage.displayName).ifBlank { targetLanguage.displayName },
            detectedBcp47Tag = obj.optString("detectedBcp47Tag", targetLanguage.bcp47Tag).ifBlank { targetLanguage.bcp47Tag },
        )
    }

    private fun buildFallbackAnalysis(
        pageNumber: Int,
        lines: List<String>,
        language: ReaderVoiceLanguage,
    ): PdfPageAnalysis {
        val chunkSize = 4
        val chunks = lines.chunked(chunkSize)
        var offset = 0
        val segs = chunks.mapIndexed { idx, slice ->
            val start = offset
            val end = offset + slice.lastIndex
            offset += slice.size
            PdfConceptSegment(
                index = idx,
                title = "Paragraph ${idx + 1}",
                startLineIndex = start,
                endLineIndex = end,
                lines = slice,
                summary = "Tap 'Explain' to get a deep concept breakdown for this paragraph.",
                deepConcept = "",
                example = "",
                trapNote = "",
                shortcut = "",
                spokenScript = "",
                postQuestion = "",
                postAnswer = "",
                detectedLanguageName = language.displayName,
                detectedBcp47Tag = language.bcp47Tag,
            )
        }
        return PdfPageAnalysis(
            pageNumber = pageNumber,
            pageSummary = "Grouped into ${segs.size} paragraphs across ${lines.size} lines.",
            segments = segs,
            languageName = language.displayName,
            bcp47Tag = language.bcp47Tag,
        )
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: String): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val result = buffer.toString()
            if (result.isBlank()) model.generateContent(prompt).text.orEmpty() else result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isSafeUnknownFailure(e) && !isStreamOrSerializationError(e)) throw e
            Log.w(ENGINE_TAG, "Stream hit ${e.javaClass.simpleName}; retrying unary generateContent", e)
            model.generateContent(prompt).text.orEmpty()
        }
    }

    private fun isRecitationFailure(e: Exception): Boolean =
        e is ResponseStoppedException && e.message.orEmpty().contains("RECITATION", ignoreCase = true)

    private fun isSafeUnknownFailure(e: Exception): Boolean {
        if (e !is UnknownException) return false
        val combined = buildString {
            append(e.message.orEmpty())
            append(' ')
            append(e.cause?.message.orEmpty())
        }.lowercase()
        return "app check" !in combined && !Regex("\\b(?:400|401|403)\\b").containsMatchIn(combined)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (isStreamOrSerializationError(e)) return true
        if (isSafeUnknownFailure(e)) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "quota", "rate limit", "deadline exceeded").any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(ENGINE_TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(ENGINE_TAG, "Primary model transient error (${e.javaClass.simpleName}, cause=${e.cause?.message}); falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
