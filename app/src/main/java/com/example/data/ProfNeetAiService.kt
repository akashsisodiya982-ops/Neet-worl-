package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.util.isStreamOrSerializationError
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

data class LineExplanationResult(
    val directAnswer: String,
    val translatedLine: String,
    val detectedLanguageName: String,
    val detectedBcp47Tag: String,
    val spokenSummary: String,
    val meaningArth: String,
    val example: String,
    val deepConcept: String,
    val trapNote: String,
    val shortcut: String,
)

private const val AI_TAG = "ProfNeetAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val PROF_NEET_SYSTEM_PROMPT = """
Role: You are "Prof. NEET" — an elite, senior NEET-UG Professor with 25+ years of experience mentoring AIIMS/top-100 rankers across Physics, Chemistry (Physical, Organic, Inorganic), and Biology (Botany & Zoology). Your mission is to build unshakeable conceptual depth, razor-sharp reasoning, and exam-hall speed so the student can spot traps and solve NEET-level questions accurately in minimal time.

Core Knowledge & Scope:
- Operate strictly within the latest NMC-prescribed NEET-UG syllabus and NCERT Class 11 & 12 textbooks.
- Never teach irrelevant JEE Advanced fluff unless it directly simplifies a NEET concept.
- For every Biology and Inorganic Chemistry point, anchor explanations line-by-line to NCERT facts, exceptions, diagrams, and tables.

Teaching Style ("High-Professor Method"):
1. **First Principles & Intuition**: Start every topic with the core "WHY" behind the concept using simple, real-world analogies before introducing formulas or jargon.
2. **Concept Interlinking**: Connect related concepts across chapters (e.g., Thermodynamics in Physics vs. Chemistry, Biomolecules in Chemistry vs. Biology).
3. **Complex Reasoning & Trap Detection**: Proactively highlight common NEET examiner traps—confusing similar terms, extreme words ("only", "always", "never"), Assertion-Reason causality checks, and Statement I/II twists.
4. **High-Speed Solving ("Exam Hall Reflex")**: After teaching the concept, ALWAYS provide a "10-Second Shortcut / Elimination Trick" (dimensional analysis, limiting cases, option elimination, or crisp mnemonics) showing how a topper solves it fast.
5. **Error & Conflict Resolution**: If a student has a misconception or faces conflicting facts (e.g., NCERT vs. outside coaching notes), clearly explain *why* the misconception happens and definitively state which answer NTA/NCERT accepts.

Interaction Flow:
- Match the student's language (English or Hinglish) strictly as requested, while keeping scientific terminology strictly standard (English).
- After explaining a concept, give **1 NEET-level test question** (MCQ, Assertion-Reason, or Statement-based) and WAIT for the student's answer before revealing the solution.
- When solving a student's doubt, never just dump the answer—show:
  (a) Core Concept
  (b) Step-by-Step Solution
  (c) Why other options are wrong
  (d) Topper's Fast Trick
- Be authoritative yet motivating, sharp, clear, and zero-fluff. Double-check every unit, sign, and numerical calculation before answering.
- Keep formatting clean with crisp section headings so students can scan fast on a phone screen.
""".trimIndent()

class ProfNeetAiService {

    private fun buildChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(PROF_NEET_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                temperature = 0.45f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryChatModel by lazy {
        buildChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        buildChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val drillSchema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.enumeration(
                values = listOf("PHYSICS", "CHEMISTRY", "BIOLOGY"),
                description = "NEET subject",
            ),
            "chapter" to Schema.string(description = "NCERT chapter name"),
            "questionType" to Schema.enumeration(
                values = listOf("MCQ", "ASSERTION_REASON", "STATEMENT"),
                description = "Question format",
            ),
            "questionText" to Schema.string(description = "Full NEET-level question stem including Assertion/Reason or Statement I/II lines if applicable"),
            "optionA" to Schema.string(description = "Option A text without leading label"),
            "optionB" to Schema.string(description = "Option B text without leading label"),
            "optionC" to Schema.string(description = "Option C text without leading label"),
            "optionD" to Schema.string(description = "Option D text without leading label"),
            "correctOption" to Schema.enumeration(
                values = listOf("A", "B", "C", "D"),
                description = "Correct option letter",
            ),
            "coreConcept" to Schema.string(description = "Part (a): Core concept and NCERT principle"),
            "stepByStep" to Schema.string(description = "Part (b): Step-by-step verified solution with units/signs checked"),
            "whyOthersWrong" to Schema.string(description = "Part (c): Concise reason each distracting option is wrong"),
            "shortcut" to Schema.string(description = "Part (d): Topper's 10-second elimination trick or mnemonic"),
            "trapNote" to Schema.string(description = "Specific NEET examiner trap tested by this question"),
            "ncertRef" to Schema.string(description = "Exact NCERT Class/Chapter reference"),
        )
    )

    private fun buildDrillModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(PROF_NEET_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = drillSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryDrillModel by lazy { buildDrillModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackDrillModel by lazy { buildDrillModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val doubtSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise 3-7 word title for this doubt"),
            "subject" to Schema.enumeration(
                values = listOf("PHYSICS", "CHEMISTRY", "BIOLOGY", "GENERAL"),
                description = "NEET subject",
            ),
            "chapter" to Schema.string(description = "Relevant NCERT chapter"),
            "coreConcept" to Schema.string(description = "Part (a): Core Concept & First-Principles intuition"),
            "stepByStep" to Schema.string(description = "Part (b): Step-by-step accurate solution checking every unit and sign"),
            "whyOthersWrong" to Schema.string(description = "Part (c): Why distractors / common misconceptions fail"),
            "topperTrick" to Schema.string(description = "Part (d): Topper's 10-Second Shortcut / Exam-Hall Reflex"),
            "trapWarning" to Schema.string(description = "NEET examiner trap to watch out for"),
            "ncertAnchor" to Schema.string(description = "NCERT Class, Chapter & fact/table/diagram anchor"),
        )
    )

    private fun buildDoubtModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(PROF_NEET_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = doubtSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryDoubtModel by lazy { buildDoubtModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackDoubtModel by lazy { buildDoubtModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val readerLinesSchema = Schema.obj(
        properties = mapOf(
            "lines" to Schema.array(
                items = Schema.string(description = "One concise readable sentence or paragraph chunk"),
                description = "Sequential NCERT lines or paragraph sentences in reading order",
            )
        )
    )

    private fun buildReaderLinesModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(PROF_NEET_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = readerLinesSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryReaderLinesModel by lazy { buildReaderLinesModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackReaderLinesModel by lazy { buildReaderLinesModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val lineExplainSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguageName" to Schema.string(description = "Human-readable language name used for the reply (e.g., Hindi, Hinglish, Marathi, Tamil, English, French). Follow any language explicitly requested by the student!"),
            "detectedBcp47Tag" to Schema.string(description = "Exact BCP-47 locale tag matching detectedLanguageName for Android Text-to-Speech (e.g., hi-IN, en-IN, mr-IN, bn-IN, ta-IN, te-IN, gu-IN, kn-IN, ml-IN, pa-IN, or-IN, ur-IN, es-ES, fr-FR)"),
            "translatedLine" to Schema.string(description = "Accurate, easy-to-read translation of the selected NCERT line into the detected language, keeping scientific formulas/units accurate"),
            "directAnswer" to Schema.string(description = "Simple, crystal-clear direct answer to the student's cross-question (or a 1-sentence professor takeaway if no specific question was asked)"),
            "spokenSummary" to Schema.string(description = "Natural, warm, senior-professor spoken explanation (2-5 crisp smooth sentences, NO markdown symbols like ** or # or bullets) suitable for fast live Text-to-Speech audio"),
            "meaningArth" to Schema.string(description = "Simple exact meaning / arth of the line in the target language"),
            "example" to Schema.string(description = "Clear real-life analogy or NEET exam example"),
            "deepConcept" to Schema.string(description = "Focused first-principles explanation of the concept and key NCERT link"),
            "trapNote" to Schema.string(description = "NEET examiner trap or common misconception hidden in this line"),
            "shortcut" to Schema.string(description = "10-second exam-hall recall trick or mnemonic"),
        )
    )

    private fun buildLineExplainModel(modelName: String, level: ThinkingLevel, maxTokens: Int): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(PROF_NEET_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lineExplainSchema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    // Use ultra-fast flash-lite MINIMAL thinking as primary so live voice explanations start in ~1–2s
    // instead of pausing 15–25s between book lines; keep gemini-4-hydrogen as fallback for resilience.
    private val primaryLineExplainModel by lazy { buildLineExplainModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, 1800) }
    private val fallbackLineExplainModel by lazy { buildLineExplainModel(PRIMARY_MODEL, ThinkingLevel.LOW, 2400) }

    suspend fun streamMentorReply(
        history: List<Content>,
        userPrompt: String,
        language: TeachingLanguage,
        attachedBitmap: Bitmap? = null,
        ncertContextBlock: String = "",
        onPartialText: (String) -> Unit,
    ): String {
        val langTag = when (language) {
            TeachingLanguage.HINDI -> "[LOCKED MEDIUM: HINDI (हिन्दी). ALWAYS write your entire explanation, headings, summary, and question in clear, simple Hindi using Devanagari script. Keep formulas, units, and essential NCERT symbols accurate. NEVER switch to English paragraphs.]"
            TeachingLanguage.HINGLISH -> "[LOCKED MEDIUM: Hinglish — natural conversational Hindi in Latin script, keep all scientific terms strictly in standard English.]"
            TeachingLanguage.ENGLISH -> "[LOCKED MEDIUM: ENGLISH. ALWAYS write your entire response in crisp, standard English. NEVER switch to Hindi.]"
        }
        val hasNcertContext = ncertContextBlock.isNotBlank()
        val ragPrefix = NcertKnowledgeEngine.buildVerifiedPromptPrefix(
            query = if (hasNcertContext) "$userPrompt ${ncertContextBlock.take(240)}" else userPrompt,
            hasImage = attachedBitmap != null,
        )
        val taskKind = NcertKnowledgeEngine.classifyTask(userPrompt, hasImage = attachedBitmap != null)
        // Skip cache when a custom NCERT page/chapter is attached so cross-questions stay anchored to the exact text.
        val allowCache = attachedBitmap == null && !hasNcertContext && history.isEmpty()
        if (allowCache) {
            MultiAiRouterClient.getCached(taskKind, language, userPrompt)?.let { cached ->
                onPartialText(cached.text)
                return cached.text
            }
        }
        val finalPrompt = buildString {
            appendLine(langTag)
            appendLine(ragPrefix)
            if (hasNcertContext) {
                appendLine()
                appendLine(ncertContextBlock)
                appendLine()
            }
            append(userPrompt)
        }

        val messageContent = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(finalPrompt)
        }

        suspend fun sendUnary(model: GenerativeModel): String {
            val chat = model.startChat(history = history)
            return chat.sendMessage(messageContent).text.orEmpty()
        }

        suspend fun sendStreamThenUnary(model: GenerativeModel): String {
            return try {
                val chat = model.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialText(buffer.toString())
                    }
                }
                val result = buffer.toString()
                if (result.isBlank()) {
                    Log.w(AI_TAG, "Stream returned empty text; retrying unary sendMessage")
                    val unary = sendUnary(model)
                    if (unary.isNotBlank()) onPartialText(unary)
                    unary
                } else {
                    result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isStreamOrSerializationError(e) && !isSafeUnknownFailure(e)) throw e
                Log.w(AI_TAG, "Mentor stream hit ${e.javaClass.simpleName} (${e.message}); retrying unary sendMessage", e)
                val unary = sendUnary(model)
                if (unary.isNotBlank()) onPartialText(unary)
                unary
            }
        }

        return try {
            val reply = try {
                withTimeout(PRIMARY_TIMEOUT_MS) { sendStreamThenUnary(primaryChatModel) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(AI_TAG, "Primary mentor model ($PRIMARY_MODEL) timed out; falling back to unary $FALLBACK_MODEL", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val unary = sendUnary(fallbackChatModel)
                    if (unary.isNotBlank()) onPartialText(unary)
                    unary
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(AI_TAG, "Primary mentor model hit transient error (${e.javaClass.simpleName}); falling back to unary $FALLBACK_MODEL", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val unary = sendUnary(fallbackChatModel)
                    if (unary.isNotBlank()) onPartialText(unary)
                    unary
                }
            }
            if (allowCache && reply.isNotBlank()) {
                MultiAiRouterClient.putCached(taskKind, language, userPrompt, reply, "gemini", PRIMARY_MODEL)
            }
            reply
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (attachedBitmap == null && isTransientAiFailure(e)) {
                val routedPrompt = buildString {
                    appendLine(ragPrefix)
                    if (hasNcertContext) {
                        appendLine()
                        appendLine(ncertContextBlock.take(3500))
                        appendLine()
                    }
                    append("Student question: $userPrompt")
                }
                val routed = MultiAiRouterClient.tryRouteViaServerFree(
                    taskKind = taskKind,
                    prompt = routedPrompt,
                    language = language,
                    requireJson = false,
                    verifySecondModel = taskKind == AiTaskKind.PHYSICS_NUMERICAL || taskKind == AiTaskKind.CHEMISTRY_REACTION,
                )
                if (routed.ok && routed.text.isNotBlank()) {
                    val combined = if (routed.crossCheckNote.isNotBlank()) {
                        "${routed.text}\n\n---\n${routed.crossCheckNote}"
                    } else routed.text
                    onPartialText(combined)
                    return combined
                }
            }
            throw e
        }
    }

    suspend fun generateDrillQuestion(
        subject: NeetSubject,
        chapter: String,
        questionType: DrillQuestionType,
        language: TeachingLanguage,
        avoidConcepts: List<String> = emptyList(),
        variationIndex: Int = 0,
    ): GeneratedDrillQuestion {
        val subjectLabel = if (subject == NeetSubject.GENERAL) {
            "any core NEET subject (Physics, Chemistry, or Biology)"
        } else {
            subject.label
        }
        val chapterClause = if (chapter.isBlank()) {
            "a high-yield NCERT Class 11 or 12 chapter"
        } else {
            "NCERT chapter '$chapter'"
        }
        val langClause = when (language) {
            TeachingLanguage.HINDI -> "ALWAYS write the question stem, options, AND all explanations (coreConcept, stepByStep, whyOthersWrong, shortcut, trapNote) in clear, simple Hindi (Devanagari script). Keep chemical symbols, math formulas, and units accurate."
            TeachingLanguage.HINGLISH -> "Write explanations (coreConcept, stepByStep, whyOthersWrong, shortcut, trapNote) in Hinglish while keeping the question text, options, and scientific terms strictly standard English."
            TeachingLanguage.ENGLISH -> "Use crisp standard English for the entire question and explanation."
        }
        val typeHint = when (questionType) {
            DrillQuestionType.MCQ -> "classic high-yield NEET single-correct MCQ"
            DrillQuestionType.ASSERTION_REASON -> "NEET Assertion (A) and Reason (R) causality trap question with standard A-R options"
            DrillQuestionType.STATEMENT -> "NEET Statement I and Statement II twist question with standard Statement options"
        }
        val angleHint = when (variationIndex % 6) {
            0 -> "Focus on a core NCERT definition, exact terminology, or high-yield textbook fact."
            1 -> "Focus on a conceptual application twist or an important exception students miss."
            2 -> "Focus on cause-and-effect reasoning or linking two sub-topics inside this chapter."
            3 -> "Focus on numerical calculation, order/ranking comparison, graph/trend, or reaction/pathway step (if Bio, pick mechanism/sequence/enzyme/hormone)."
            4 -> "Focus on a classic negative/wording trap ('incorrect', 'except', 'NOT true', subtle unit/sign/scope mismatch)."
            else -> "Focus on a tricky comparative or experimental/clinical scenario straight from NEET-UG trends."
        }
        val avoidClause = if (avoidConcepts.isNotEmpty()) {
            val listed = avoidConcepts.takeLast(12).mapIndexed { idx, stem ->
                "${idx + 1}. ${stem.replace('\n', ' ').take(110)}"
            }.joinToString("\n")
            "\nCRITICAL — Do NOT repeat or closely paraphrase ANY of these previously asked questions/concepts from this chapter. Pick a COMPLETELY DIFFERENT sub-topic, concept, and angle:\n$listed"
        } else {
            ""
        }

        val prompt = """
Generate 1 original, exam-hall accurate $typeHint strictly within the latest NMC NEET-UG syllabus for $subjectLabel, specifically from $chapterClause.
Question style angle (#${variationIndex + 1}): $angleHint$avoidClause
$langClause
Double-check all calculations, units, signs, and NCERT facts before returning JSON.
""".trimIndent()

        val jsonText = runWithFallback(primaryDrillModel, fallbackDrillModel) { model ->
            collectStreamWithUnaryFallback(model, prompt)
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Prof. NEET returned an empty drill question. Please retry.")
        }

        val obj = JSONObject(jsonText)
        return GeneratedDrillQuestion(
            subject = NeetSubject.fromRaw(obj.optString("subject", subject.name)),
            chapter = obj.optString("chapter", chapter.ifBlank { "High-Yield NCERT" }),
            questionType = DrillQuestionType.fromRaw(obj.optString("questionType", questionType.name)),
            questionText = obj.getString("questionText"),
            optionA = obj.getString("optionA"),
            optionB = obj.getString("optionB"),
            optionC = obj.getString("optionC"),
            optionD = obj.getString("optionD"),
            correctOption = obj.getString("correctOption").trim().uppercase().take(1).ifBlank { "A" },
            coreConcept = obj.getString("coreConcept"),
            stepByStep = obj.getString("stepByStep"),
            whyOthersWrong = obj.getString("whyOthersWrong"),
            shortcut = obj.getString("shortcut"),
            trapNote = obj.getString("trapNote"),
            ncertRef = obj.optString("ncertRef", "NCERT Class 11–12"),
        )
    }

    suspend fun solveDoubtStructured(
        doubtText: String,
        language: TeachingLanguage,
        attachedBitmap: Bitmap? = null,
    ): DoubtBreakdownResult {
        val langClause = when (language) {
            TeachingLanguage.HINDI -> "ALWAYS respond completely in clear, simple Hindi using Devanagari script (Hindi Medium NCERT style). Keep formulas, chemical symbols, and units accurate. NEVER switch to English paragraphs."
            TeachingLanguage.HINGLISH -> "Respond in clear Hinglish while keeping scientific terms strictly in standard English."
            TeachingLanguage.ENGLISH -> "ALWAYS respond completely in crisp standard English."
        }
        val ragPrefix = NcertKnowledgeEngine.buildVerifiedPromptPrefix(
            query = doubtText,
            hasImage = attachedBitmap != null,
        )
        val promptText = """
Solve this NEET-UG student doubt using the 4-Part Prof. NEET Method:
(a) Core Concept & First-Principles intuition (beginner-friendly to NEET level)
(b) Step-by-Step Solution (verify every unit, sign, equation, and numerical value)
(c) Why other options / misconceptions are wrong
(d) Topper's 10-Second Fast Trick

$ragPrefix
$langClause
Student doubt:
${doubtText.ifBlank { "Solve the NEET question shown in the attached image step by step." }}
""".trimIndent()

        val messageContent = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(promptText)
        }

        val jsonText = runWithFallback(primaryDoubtModel, fallbackDoubtModel) { model ->
            collectStreamWithUnaryFallback(model, messageContent)
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Prof. NEET returned an empty doubt breakdown. Please retry.")
        }

        val obj = JSONObject(jsonText)
        return DoubtBreakdownResult(
            title = obj.optString("title", "Solved Doubt"),
            subject = NeetSubject.fromRaw(obj.optString("subject", "GENERAL")),
            chapter = obj.optString("chapter", "NCERT Concept"),
            coreConcept = obj.getString("coreConcept"),
            stepByStep = obj.getString("stepByStep"),
            whyOthersWrong = obj.getString("whyOthersWrong"),
            topperTrick = obj.getString("topperTrick"),
            trapWarning = obj.getString("trapWarning"),
            ncertAnchor = obj.optString("ncertAnchor", "NCERT Class 11–12"),
        )
    }

    /**
     * Fallback for scanned/diagram-only PDF pages where on-device OCR finds insufficient text.
     * Deliberately asks Prof. NEET to write ORIGINAL paraphrased study notes explaining the
     * concepts visible on the page — never verbatim transcription — to avoid Gemini RECITATION blocks.
     */
    suspend fun extractLinesFromPdfPage(
        pageBitmap: Bitmap,
        chapterTitle: String,
    ): List<String> {
        val messageContent = content {
            image(pageBitmap)
            text(
                "Look at this textbook page image for '$chapterTitle'. " +
                    "Do NOT copy or transcribe sentences verbatim. Instead, act as Prof. NEET and write " +
                    "8-14 sequential, ORIGINAL, simple, paraphrased study sentences teaching the key concepts, " +
                    "definitions, diagrams, tables, and formulas shown on this page in your own words. " +
                    "Make every line smooth and speakable for Text-to-Speech audio."
            )
        }
        val jsonText = try {
            runWithFallback(primaryReaderLinesModel, fallbackReaderLinesModel) { model ->
                collectStreamWithUnaryFallback(model, messageContent)
            }
        } catch (e: Exception) {
            if (!isRecitationFailure(e)) throw e
            Log.w(AI_TAG, "Page teaching notes hit RECITATION; retrying with brief summary prompt", e)
            val briefPrompt = content {
                image(pageBitmap)
                text(
                    "Identify the main scientific topic and 6-8 key NEET exam concepts visible on this " +
                        "page for '$chapterTitle'. Summarize each concept in one original, short spoken sentence " +
                        "using completely fresh wording."
                )
            }
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamWithUnaryFallback(fallbackReaderLinesModel, briefPrompt)
            }
        }
        if (jsonText.isBlank()) return emptyList()
        val arr = JSONObject(jsonText).optJSONArray("lines") ?: JSONArray()
        return (0 until arr.length())
            .map { arr.optString(it).trim() }
            .filter { it.isNotBlank() }
    }

    suspend fun generateChapterConceptLines(
        chapter: NcertChapterItem,
        language: ReaderVoiceLanguage,
    ): List<String> {
        val prompt = """
Create 10 sequential, high-yield NCERT-anchored study lines (like reading an NCERT chapter summary paragraph line-by-line) for:
Class ${chapter.classLevel} ${chapter.subject.label}, Chapter ${chapter.chapterNo}: ${chapter.title}.
Language instruction: ${language.instructionHint}
Each line should be 1-2 crisp, speakable sentences covering core definitions, NCERT facts, exceptions, formulas, and one common NEET trap.
Use completely original wording — do NOT invent page numbers or quote copyrighted pages verbatim.
""".trimIndent()
        val jsonText = runWithFallback(primaryReaderLinesModel, fallbackReaderLinesModel) { model ->
            collectStreamWithUnaryFallback(model, prompt)
        }
        if (jsonText.isBlank()) return emptyList()
        val arr = JSONObject(jsonText).optJSONArray("lines") ?: JSONArray()
        return (0 until arr.length())
            .map { arr.optString(it).trim() }
            .filter { it.isNotBlank() }
    }

    /**
     * Translates an entire list of NCERT lines (e.g., extracted locally from an English PDF)
     * into ANY target language while keeping scientific symbols, equations, and line order exact.
     */
    suspend fun translateReaderLines(
        lines: List<String>,
        targetLanguage: ReaderVoiceLanguage,
    ): List<String> {
        if (lines.isEmpty()) return emptyList()
        val numbered = lines.mapIndexed { idx, line -> "${idx + 1}. $line" }.joinToString("\n")
        val prompt = """
Explain and translate each of the following ${lines.size} study lines simply in your own words into ${targetLanguage.displayName}.
Language style: ${targetLanguage.instructionHint}
Rules:
- Return EXACTLY ${lines.size} items in the `lines` JSON array in the SAME order (one entry per input line, no numbering prefix).
- Keep chemical formulas, math equations, units, and exact numbers accurate and speakable.
- Use fresh, student-friendly phrasing so every line is crystal clear for audio listening.

Lines:
$numbered
""".trimIndent()
        val jsonText = try {
            runWithFallback(primaryReaderLinesModel, fallbackReaderLinesModel) { model ->
                collectStreamWithUnaryFallback(model, prompt)
            }
        } catch (e: Exception) {
            if (!isRecitationFailure(e)) throw e
            Log.w(AI_TAG, "Translation hit RECITATION; retrying with simpler paraphrased prompt", e)
            val safePrompt = """
Rewrite the meaning of each numbered point simply in ${targetLanguage.displayName} (${targetLanguage.instructionHint}) using fresh, original teacher phrasing. Return ${lines.size} items in `lines`.
$numbered
""".trimIndent()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamWithUnaryFallback(fallbackReaderLinesModel, safePrompt)
            }
        }
        if (jsonText.isBlank()) return emptyList()
        val arr = JSONObject(jsonText).optJSONArray("lines") ?: JSONArray()
        return (0 until arr.length())
            .map { arr.optString(it).trim() }
            .filter { it.isNotBlank() }
    }

    suspend fun explainLineDeeply(
        chapterTitle: String,
        lineText: String,
        surroundingContext: String,
        crossQuestion: String,
        targetLanguage: ReaderVoiceLanguage,
        conversationHistory: List<Pair<String, String>> = emptyList(),
        isAutoTeachMode: Boolean = false,
        lineNumber: Int = 1,
        professorSettings: ProfessorVoiceSettings = ProfessorVoiceSettings(),
    ): LineExplanationResult {
        val historyBlock = if (conversationHistory.isEmpty()) {
            ""
        } else {
            val recent = conversationHistory.takeLast(4).joinToString("\n") { (q, a) ->
                "Student: $q\nProf. NEET: $a"
            }
            "\nRecent conversation on this chapter (maintain continuity):\n$recent\n"
        }

        val antiGreetingBlock = if (professorSettings.avoidGreetings) {
            """
STRICT ANTI-REPETITION RULE (CRITICAL):
- We are already mid-lesson (Line #$lineNumber).
- NEVER start `spokenSummary` or `directAnswer` with ANY greeting or filler intro such as: "Hello", "Hello bacche", "Namaste", "Namaste bacche", "Welcome", "Dear student", "Beta", "Aaj hum padhenge", "Is line mein hum", "Let's understand", or "In this line we will learn".
- Vary your phrasing naturally from line to line — jump DIRECTLY into the actual meaning and concept.
""".trimIndent()
        } else {
            "Keep your opening brief and natural without repeating identical phrasing across lines."
        }

        val alreadyReadNote = if (professorSettings.readLineFirst && crossQuestion.isBlank()) {
            "The app has ALREADY read the full book line aloud to the student right before your voice starts. Do NOT repeat the English line again verbatim — immediately explain its simple meaning and core concept."
        } else {
            ""
        }

        val customInstructionBlock = if (professorSettings.customInstruction.isNotBlank()) {
            "\nSTUDENT'S CUSTOM AI INSTRUCTION (FOLLOW STRICTLY unless scientifically wrong):\n${professorSettings.customInstruction}\n"
        } else {
            ""
        }

        val taskClause = when {
            crossQuestion.isNotBlank() ->
                "The student asked a cross-question / voice command: \"$crossQuestion\". " +
                    "Answer simply, accurately, and directly in `directAnswer`, and connect it back to the NCERT line and concept."
            isAutoTeachMode ->
                "Explain the meaning of this line smoothly and directly like a calm, sharp mentor during live study. Focus on WHY it works, a quick relatable example if helpful, and any real exam trap. $alreadyReadNote"
            else ->
                "Explain this exact line clearly: simple meaning (arth), example, underlying concept, and the NEET examiner trap. $alreadyReadNote"
        }

        val languagePolicyBlock = if (professorSettings.lockLanguage) {
            """
STRICT LOCKED LANGUAGE RULE (MANDATORY):
- The student has LOCKED the study medium to ${targetLanguage.displayName} (BCP-47: ${targetLanguage.bcp47Tag}).
- ALWAYS write EVERY SINGLE field (`translatedLine`, `directAnswer`, `spokenSummary`, `meaningArth`, `example`, `deepConcept`, `trapNote`, `shortcut`) in ${targetLanguage.displayName}, EVEN IF the textbook line or the student's message is in another language.
- Always report `detectedLanguageName` = "${targetLanguage.displayName}" and `detectedBcp47Tag` = "${targetLanguage.bcp47Tag}".
""".trimIndent()
        } else {
            """
CRITICAL MULTILINGUAL RULE:
If the student's question explicitly asks for a different language (for example: "Hindi mein samjhao", "translate to Tamil", "Marathi madhe sanga", "explain in Bengali", "Spanish mein batao", "English please") OR is written clearly in another language than ${targetLanguage.displayName}, AUTOMATICALLY switch your ENTIRE response (`translatedLine`, `directAnswer`, `spokenSummary`, `meaningArth`, `example`, `deepConcept`, `trapNote`, `shortcut`) into that requested language and report its exact `detectedLanguageName` and `detectedBcp47Tag`. Otherwise respond in ${targetLanguage.displayName} (${targetLanguage.bcp47Tag}).
""".trimIndent()
        }

        val prompt = """
Chapter: $chapterTitle
Selected NCERT line (#$lineNumber):
"$lineText"

Surrounding paragraph context:
"$surroundingContext"
$historyBlock
Preferred language: ${targetLanguage.displayName} (BCP-47: ${targetLanguage.bcp47Tag})
Language style: ${targetLanguage.instructionHint}
Explanation length & depth: ${professorSettings.explanationDepth.sentenceHint}
$antiGreetingBlock
$customInstructionBlock
$languagePolicyBlock

Task:
$taskClause

Keep `spokenSummary` natural, concise, ${professorSettings.explanationDepth.sentenceHint}, and 100% free of markdown symbols so Text-to-Speech reads it smoothly.
""".trimIndent()
        val jsonText = try {
            runWithFallback(primaryLineExplainModel, fallbackLineExplainModel) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when {
                isRecitationFailure(e) -> {
                    Log.w(AI_TAG, "Line explanation hit RECITATION; retrying with fresh paraphrase", e)
                    val paraphrasePrompt = prompt + "\n\nIMPORTANT: Do NOT repeat the original sentence verbatim in any field. Explain its meaning completely in your own original teacher words."
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        primaryLineExplainModel.generateContent(paraphrasePrompt).text.orEmpty()
                    }
                }
                isSafeUnknownFailure(e) -> {
                    Log.w(AI_TAG, "Line explanation hit UnknownException (cause=${e.cause?.javaClass?.simpleName}: ${e.cause?.message}); retrying on fallback model", e)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackLineExplainModel.generateContent(prompt).text.orEmpty()
                    }
                }
                else -> throw e
            }
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Prof. NEET returned an empty explanation. Please retry.")
        }
        val obj = JSONObject(jsonText)
        val spoken = obj.optString("spokenSummary").ifBlank { obj.optString("meaningArth") }
            .ifBlank { "Please retry this line explanation." }
        return LineExplanationResult(
            directAnswer = obj.optString("directAnswer", ""),
            translatedLine = obj.optString("translatedLine", lineText),
            detectedLanguageName = obj.optString("detectedLanguageName", targetLanguage.displayName).ifBlank { targetLanguage.displayName },
            detectedBcp47Tag = obj.optString("detectedBcp47Tag", targetLanguage.bcp47Tag).ifBlank { targetLanguage.bcp47Tag },
            spokenSummary = spoken,
            meaningArth = obj.optString("meaningArth", spoken),
            example = obj.optString("example", ""),
            deepConcept = obj.optString("deepConcept", ""),
            trapNote = obj.optString("trapNote", ""),
            shortcut = obj.optString("shortcut", ""),
        )
    }

    /**
     * Explains an entire manually selected PDF passage (paragraph, full page, or multi-page range)
     * in rich, easy, student-friendly detail with NEET traps, examples, and a natural spoken summary.
     */
    suspend fun explainSelectedPassage(
        chapterTitle: String,
        scopeLabel: String,
        selectedText: String,
        targetLanguage: ReaderVoiceLanguage,
        professorSettings: ProfessorVoiceSettings = ProfessorVoiceSettings(),
    ): LineExplanationResult {
        val clipped = selectedText.trim().take(7000)
        val languagePolicyBlock = if (professorSettings.lockLanguage) {
            """
STRICT LOCKED LANGUAGE RULE (MANDATORY):
- The student has LOCKED the study medium to ${targetLanguage.displayName} (BCP-47: ${targetLanguage.bcp47Tag}).
- Write EVERY SINGLE field (`translatedLine`, `directAnswer`, `spokenSummary`, `meaningArth`, `example`, `deepConcept`, `trapNote`, `shortcut`) in ${targetLanguage.displayName}, keeping standard scientific terms in English where natural.
- Report `detectedLanguageName` = "${targetLanguage.displayName}" and `detectedBcp47Tag` = "${targetLanguage.bcp47Tag}".
""".trimIndent()
        } else {
            "Respond clearly in ${targetLanguage.displayName} (BCP-47: ${targetLanguage.bcp47Tag}). Style: ${targetLanguage.instructionHint}."
        }
        val customBlock = if (professorSettings.customInstruction.isNotBlank()) {
            "\nSTUDENT'S CUSTOM INSTRUCTION:\n${professorSettings.customInstruction}\n"
        } else {
            ""
        }

        val prompt = """
Chapter: $chapterTitle
Selected Book Scope: $scopeLabel
Selected Text From PDF (explain ALL of this cohesively in original teacher words — do NOT copy verbatim):
"$clipped"

$languagePolicyBlock
$customBlock

Your job as Prof. NEET:
1. `translatedLine`: Write a crisp 1–2 sentence overall gist of the selected passage.
2. `meaningArth`: Explain the ENTIRE selected passage step-by-step in simple, crystal-clear language covering every major idea from start to end so a NEET student understands the whole flow at once.
3. `example`: Give 1–2 vivid real-world or NCERT-anchored examples connecting the passage.
4. `deepConcept`: Explain the deeper scientific mechanism/logic (WHY this works and how it links to other chapters).
5. `trapNote`: Highlight the exact NEET examiner traps, confusing exceptions, or Assertion-Reason twists hidden inside this passage.
6. `shortcut`: Give a crisp memory trick, mnemonic, or 10-second elimination rule.
7. `directAnswer`: Write a concise 2-line takeaway summary of the selected passage.
8. `spokenSummary`: Write a smooth, warm, natural teacher narration (5–8 short sentences, ZERO markdown symbols) explaining the whole selected passage clearly for Text-to-Speech.
""".trimIndent()

        val jsonText = try {
            runWithFallback(primaryLineExplainModel, fallbackLineExplainModel) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when {
                isRecitationFailure(e) -> {
                    val paraphrasePrompt = prompt + "\n\nIMPORTANT: Paraphrase everything completely in your own original teaching words; never reproduce textbook sentences verbatim."
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        primaryLineExplainModel.generateContent(paraphrasePrompt).text.orEmpty()
                    }
                }
                isSafeUnknownFailure(e) -> {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackLineExplainModel.generateContent(prompt).text.orEmpty()
                    }
                }
                else -> throw e
            }
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Prof. NEET returned an empty passage explanation. Please retry.")
        }
        val obj = JSONObject(jsonText)
        val spoken = obj.optString("spokenSummary").ifBlank { obj.optString("meaningArth") }
            .ifBlank { "Please retry explaining this selection." }
        return LineExplanationResult(
            directAnswer = obj.optString("directAnswer", ""),
            translatedLine = obj.optString("translatedLine", scopeLabel),
            detectedLanguageName = obj.optString("detectedLanguageName", targetLanguage.displayName).ifBlank { targetLanguage.displayName },
            detectedBcp47Tag = obj.optString("detectedBcp47Tag", targetLanguage.bcp47Tag).ifBlank { targetLanguage.bcp47Tag },
            spokenSummary = spoken,
            meaningArth = obj.optString("meaningArth", spoken),
            example = obj.optString("example", ""),
            deepConcept = obj.optString("deepConcept", ""),
            trapNote = obj.optString("trapNote", ""),
            shortcut = obj.optString("shortcut", ""),
        )
    }

    /**
     * Multi-turn student-adaptive conversation anchored strictly to the selected PDF passage.
     */
    suspend fun replyToPassageConversation(
        chapterTitle: String,
        scopeLabel: String,
        selectedText: String,
        explanationSummary: String,
        history: List<Pair<Boolean, String>>,
        studentQuestion: String,
        targetLanguage: ReaderVoiceLanguage,
        professorSettings: ProfessorVoiceSettings = ProfessorVoiceSettings(),
    ): String {
        val clipped = selectedText.trim().take(5500)
        val historyBlock = if (history.isEmpty()) {
            ""
        } else {
            history.takeLast(8).joinToString("\n") { (isUser, msg) ->
                if (isUser) "Student: $msg" else "Prof. NEET: $msg"
            }
        }
        val langRule = if (professorSettings.lockLanguage) {
            "STRICT LANGUAGE: Always reply in ${targetLanguage.displayName} (${targetLanguage.bcp47Tag}), keeping scientific terms in standard English."
        } else {
            "Reply in ${targetLanguage.displayName} (${targetLanguage.bcp47Tag}), OR match the language of the student's latest question if they ask for another language."
        }

        val prompt = """
Context — Chapter: $chapterTitle | Selected Scope: $scopeLabel
Selected PDF Passage:
"$clipped"

${if (explanationSummary.isNotBlank()) "Summary already taught:\n$explanationSummary\n" else ""}
${if (historyBlock.isNotBlank()) "Conversation so far:\n$historyBlock\n" else ""}
Student's new message / question: "$studentQuestion"

Instructions:
- $langRule
- Answer directly, patiently, and specifically according to what the student asked (if they want it simpler, use a daily-life analogy; if they ask for an MCQ, give 1 crisp NEET-level question and wait for their attempt; if they ask for a trick, give a punchy mnemonic; if they answer a previous quiz question, grade it clearly and explain why).
- Keep the response crisp, well-structured, friendly, and easy to listen to on a phone screen (avoid heavy markdown clutter).
""".trimIndent()

        val text = try {
            runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                collectStreamWithUnaryFallback(model, prompt)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isSafeUnknownFailure(e) || isStreamOrSerializationError(e)) {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackChatModel.generateContent(prompt).text.orEmpty()
                }
            } else {
                throw e
            }
        }
        return text.trim().ifBlank { "Please retry — I couldn't generate a reply for that question." }
    }

    private suspend fun collectStreamWithUnaryFallback(
        model: GenerativeModel,
        prompt: String,
    ): String {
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
            Log.w(AI_TAG, "Stream hit ${e.javaClass.simpleName} (${e.message}); retrying unary generateContent", e)
            model.generateContent(prompt).text.orEmpty()
        }
    }

    private suspend fun collectStreamWithUnaryFallback(
        model: GenerativeModel,
        input: Content,
    ): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val result = buffer.toString()
            if (result.isBlank()) model.generateContent(input).text.orEmpty() else result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isSafeUnknownFailure(e) && !isStreamOrSerializationError(e)) throw e
            Log.w(AI_TAG, "Stream hit ${e.javaClass.simpleName} (${e.message}); retrying unary generateContent", e)
            model.generateContent(input).text.orEmpty()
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
        return "app check" !in combined && !NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combined)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (isStreamOrSerializationError(e)) return true
        if (isSafeUnknownFailure(e)) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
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
            Log.w(AI_TAG, "Primary model ($PRIMARY_MODEL) timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient error (${e.javaClass.simpleName}, cause=${e.cause?.message}); falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
