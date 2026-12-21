package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val MASTERY_TAG = "MasteryAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

/**
 * Dedicated Gemini AI engine powering Prof. NEET's complete mastery suite:
 * Flowcharts, Mnemonics/Flashcards, Cheat Sheets, Depth Ladder, Feynman Mode,
 * Trap Highlighter, Page-to-Quiz, Audio Revision Podcast, Timed Mock Post-Mortem,
 * Numerical Coach, and Diagram Labeling Quiz.
 */
class MasteryAiService {

    private fun buildJsonModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                temperature = 0.35f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun languageDirective(lang: TeachingLanguage): String = when (lang) {
        TeachingLanguage.ENGLISH ->
            "STRICT LANGUAGE LOCK: Reply in crisp, clear English ONLY. Keep scientific symbols and NCERT terminology standard."
        TeachingLanguage.HINDI ->
            "STRICT LANGUAGE LOCK: Reply in clear, easy natural Hindi written in Devanagari script ONLY (for Hindi TTS and Hindi-medium students). Keep formulas, chemical symbols, and essential NCERT terms accurate."
        TeachingLanguage.HINGLISH ->
            "STRICT LANGUAGE LOCK: Reply in natural conversational Hinglish (easy Hindi written in Roman letters mixed with standard English scientific terms)."
    }

    private fun isRetryable(t: Throwable): Boolean {
        if (t is QuotaExceededException || t is ServerException || t is RequestTimeoutException || t is TimeoutCancellationException) {
            return true
        }
        val msg = t.message.orEmpty().lowercase()
        if (msg.contains("400") || msg.contains("401") || msg.contains("403") || msg.contains("app check")) {
            return false
        }
        return t is UnknownException || msg.contains("unavailable") || msg.contains("overloaded") || msg.contains("503") || msg.contains("429")
    }

    private suspend fun callJson(prompt: String, bitmap: Bitmap? = null): String {
        val reqContent = content {
            if (bitmap != null) image(bitmap)
            text(prompt)
        }
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContent(reqContent).text.orEmpty()
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Log.w(MASTERY_TAG, "Primary timed out, trying fallback")
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContent(reqContent).text.orEmpty()
            }
        } catch (e: Exception) {
            if (!isRetryable(e)) throw e
            Log.w(MASTERY_TAG, "Primary failed (${e.javaClass.simpleName}), failing over to $FALLBACK_MODEL")
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContent(reqContent).text.orEmpty()
            }
        }
    }

    private fun parseJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        return JSONObject(slice)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            optString(i).trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun contextSnippet(topicTitle: String, pageLines: List<String>): String {
        val body = pageLines.take(28).mapIndexed { i, l -> "${i + 1}. $l" }.joinToString("\n")
        return if (body.isNotBlank()) {
            "TOPIC: $topicTitle\nSOURCE BOOK LINES:\n$body"
        } else {
            "TOPIC: $topicTitle (latest NMC/NCERT Class 11–12 NEET-UG syllabus)"
        }
    }

    // 1. Visual Revision Flowchart
    suspend fun generateFlowchart(
        topicTitle: String,
        pageLines: List<String>,
        language: TeachingLanguage,
    ): RevisionFlowchart {
        val prompt = """
You are Prof. NEET creating an interactive step-by-step visual revision flowchart for a NEET-UG aspirant.
${languageDirective(language)}

${contextSnippet(topicTitle, pageLines)}

Return ONLY valid JSON with this exact structure (5 to 7 concise, sequential nodes):
{
  "topicTitle": "string",
  "overview": "1-2 crisp lines",
  "nodes": [
    {
      "stepNumber": 1,
      "title": "short node heading (3-6 words)",
      "shortFact": "1 crisp memory fact or formula",
      "detailExplanation": "2-3 clear sentences explaining why this step matters for NEET",
      "connectorLabel": "short arrow label to next step, e.g. leads to / catalyzes / inhibits / yields",
      "isTrapNode": false
    }
  ]
}
Mark 1-2 nodes where examiners frequently trick students with "isTrapNode": true.
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
        val nodes = (0 until nodesArr.length()).mapNotNull { i ->
            val n = nodesArr.optJSONObject(i) ?: return@mapNotNull null
            FlowchartNode(
                stepNumber = n.optInt("stepNumber", i + 1),
                title = n.optString("title", "Step ${i + 1}"),
                shortFact = n.optString("shortFact"),
                detailExplanation = n.optString("detailExplanation"),
                connectorLabel = n.optString("connectorLabel"),
                isTrapNode = n.optBoolean("isTrapNode", false),
            )
        }
        return RevisionFlowchart(
            topicTitle = obj.optString("topicTitle", topicTitle),
            overview = obj.optString("overview"),
            nodes = nodes,
        )
    }

    // 2. Desi Mnemonics & Recall Flashcards
    suspend fun generateMnemonicsAndFlashcards(
        topicTitle: String,
        pageLines: List<String>,
        language: TeachingLanguage,
    ): MnemonicsPack {
        val prompt = """
You are Prof. NEET creating ultra-sticky memory mnemonics and active-recall flip flashcards for NEET-UG.
${languageDirective(language)}

${contextSnippet(topicTitle, pageLines)}

Return ONLY valid JSON:
{
  "topicTitle": "string",
  "mnemonics": [
    {
      "title": "what it helps recall",
      "mnemonicLine": "memorable catchy Hindi/Hinglish/English acronym or rhyme",
      "decoding": "exact word-by-word breakdown",
      "ncertLink": "short chapter/fact anchor"
    }
  ],
  "flashcards": [
    {
      "front": "crisp recall question / exception / formula prompt",
      "back": "exact NCERT answer",
      "trick": "1-line quick recall clue"
    }
  ]
}
Generate 3-4 mnemonics and 5-6 high-yield flashcards strictly accurate to NCERT.
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val mArr = obj.optJSONArray("mnemonics") ?: JSONArray()
        val mnemonics = (0 until mArr.length()).mapNotNull { i ->
            val m = mArr.optJSONObject(i) ?: return@mapNotNull null
            MnemonicItem(
                title = m.optString("title"),
                mnemonicLine = m.optString("mnemonicLine"),
                decoding = m.optString("decoding"),
                ncertLink = m.optString("ncertLink"),
            )
        }
        val fArr = obj.optJSONArray("flashcards") ?: JSONArray()
        val flashcards = (0 until fArr.length()).mapNotNull { i ->
            val f = fArr.optJSONObject(i) ?: return@mapNotNull null
            FlashcardItem(
                front = f.optString("front"),
                back = f.optString("back"),
                trick = f.optString("trick"),
            )
        }
        return MnemonicsPack(
            topicTitle = obj.optString("topicTitle", topicTitle),
            mnemonics = mnemonics,
            flashcards = flashcards,
        )
    }

    // 3. One-Page Cheat Sheet
    suspend fun generateCheatSheet(
        topicTitle: String,
        pageLines: List<String>,
        language: TeachingLanguage,
    ): OnePageCheatSheet {
        val prompt = """
You are Prof. NEET creating a crisp 1-page last-minute revision cheat sheet for NEET-UG.
${languageDirective(language)}

${contextSnippet(topicTitle, pageLines)}

Return ONLY valid JSON:
{
  "topicTitle": "string",
  "goldenSummary": "2-sentence overview of the entire topic",
  "formulasAndReactions": [
    { "heading": "category", "bullets": ["concise bullet 1", "concise bullet 2"] }
  ],
  "exceptionsAndNumbers": ["important exception, limit, pH, constant, or NCERT value"],
  "scientistsAndYears": ["Scientist (Year) - contribution, or key milestone"]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val secArr = obj.optJSONArray("formulasAndReactions") ?: JSONArray()
        val sections = (0 until secArr.length()).mapNotNull { i ->
            val s = secArr.optJSONObject(i) ?: return@mapNotNull null
            CheatSheetSection(
                heading = s.optString("heading", "Key Points"),
                bullets = s.optJSONArray("bullets").toStringList(),
            )
        }
        return OnePageCheatSheet(
            topicTitle = obj.optString("topicTitle", topicTitle),
            goldenSummary = obj.optString("goldenSummary"),
            formulasAndReactions = sections,
            exceptionsAndNumbers = obj.optJSONArray("exceptionsAndNumbers").toStringList(),
            scientistsAndYears = obj.optJSONArray("scientistsAndYears").toStringList(),
        )
    }

    // 4. Cross-Question Depth Ladder (Easy -> Hard -> Ranker)
    suspend fun generateDepthLadder(
        topicTitle: String,
        activeLine: String,
        language: TeachingLanguage,
    ): DepthLadderResult {
        val prompt = """
You are Prof. NEET explaining ONE tough NEET concept across 3 progressive mastery levels.
${languageDirective(language)}

TOPIC: $topicTitle
FOCUS LINE: "$activeLine"

Return ONLY valid JSON:
{
  "topicLine": "short heading for the focus line",
  "level1Analogy": "Easy everyday analogy/story anyone can picture immediately (2-3 sentences)",
  "level2NcertLogic": "Exact NCERT scientific reasoning & mechanism (3-4 sentences)",
  "level3RankerTrap": "Topper/AIIMS-level edge case, exception, and how NTA twists it (3-4 sentences)",
  "spokenScript": "Smooth natural audio walkthrough connecting all 3 levels for Text-to-Speech (5-7 sentences, no markdown)"
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        return DepthLadderResult(
            topicLine = obj.optString("topicLine", activeLine.take(60)),
            level1Analogy = obj.optString("level1Analogy"),
            level2NcertLogic = obj.optString("level2NcertLogic"),
            level3RankerTrap = obj.optString("level3RankerTrap"),
            spokenScript = obj.optString("spokenScript"),
        )
    }

    // 5. Feynman Reverse-Teaching Evaluator
    suspend fun evaluateFeynman(
        topicTitle: String,
        sourceLines: List<String>,
        studentExplanation: String,
        language: TeachingLanguage,
    ): FeynmanEvaluation {
        val prompt = """
You are Prof. NEET grading a student's Feynman "Teach It Back" explanation strictly against NCERT facts.
${languageDirective(language)}

${contextSnippet(topicTitle, sourceLines)}
STUDENT EXPLAINED: "$studentExplanation"

Return ONLY valid JSON:
{
  "scoreOutOf10": 7,
  "verdict": "crisp encouraging 1-line verdict",
  "whatYouGotRight": "specific correct concepts the student grasped",
  "missedNcertPoints": "specific NCERT lines, keywords, or exceptions the student missed or misstated",
  "topperPolishLine": "one crisp textbook-grade sentence they can say/remember in the exam hall",
  "spokenFeedback": "warm concise spoken coaching feedback (3-4 sentences, no markdown)"
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        return FeynmanEvaluation(
            scoreOutOf10 = obj.optInt("scoreOutOf10", 5).coerceIn(0, 10),
            verdict = obj.optString("verdict"),
            whatYouGotRight = obj.optString("whatYouGotRight"),
            missedNcertPoints = obj.optString("missedNcertPoints"),
            topperPolishLine = obj.optString("topperPolishLine"),
            spokenFeedback = obj.optString("spokenFeedback"),
        )
    }

    // 6. Exam-Day Trap Highlighter
    suspend fun detectPageTraps(
        topicTitle: String,
        pageLines: List<String>,
        language: TeachingLanguage,
    ): List<PageTrapAlert> {
        val prompt = """
You are Prof. NEET scanning textbook lines to spot NEET exam-day traps (words like "only", "except", "all", "never", "mostly", exact numerical values, exceptions, confusing pairs, or Hindi equivalents केवल/सिवाय/सभी/अपवाद).
${languageDirective(language)}

${contextSnippet(topicTitle, pageLines)}

Return ONLY valid JSON:
{
  "traps": [
    {
      "lineIndex": 0,
      "triggerWord": "only / exception / value",
      "quotedExcerpt": "short 5-10 word snippet from that line",
      "whyItTraps": "how NTA twists this into an Assertion-Reason or Statement trap",
      "safeRule": "exact safe fact to memorize"
    }
  ]
}
Return 3 to 6 highest-yield traps using 0-based lineIndex matching the numbered source lines above.
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val arr = obj.optJSONArray("traps") ?: JSONArray()
        val maxIdx = (pageLines.size - 1).coerceAtLeast(0)
        return (0 until arr.length()).mapNotNull { i ->
            val t = arr.optJSONObject(i) ?: return@mapNotNull null
            PageTrapAlert(
                lineIndex = t.optInt("lineIndex", 0).coerceIn(0, maxIdx),
                triggerWord = t.optString("triggerWord"),
                quotedExcerpt = t.optString("quotedExcerpt"),
                whyItTraps = t.optString("whyItTraps"),
                safeRule = t.optString("safeRule"),
            )
        }
    }

    // 7. Page-to-Quiz Generator (exact lines -> 5 NEET questions)
    suspend fun generatePageQuiz(
        topicTitle: String,
        pageLines: List<String>,
        language: TeachingLanguage,
    ): List<PageQuizQuestion> {
        val prompt = """
You are Prof. NEET creating 5 exam-hall NEET-UG questions directly from the exact textbook lines below. Mix formats: MCQ, Assertion-Reason, Statement I & II, Match-the-Column (text format), or Numerical.
${languageDirective(language)}

${contextSnippet(topicTitle, pageLines)}

Return ONLY valid JSON:
{
  "questions": [
    {
      "questionText": "complete NEET-level question",
      "questionType": "MCQ | Assertion-Reason | Statement I & II | Numerical",
      "options": ["A text", "B text", "C text", "D text"],
      "correctOption": "A",
      "explanation": "clear NCERT reasoning referencing exact fact",
      "sourceLineIndex": 0,
      "trapHint": "1-line trap warning"
    }
  ]
}
Use 0-based sourceLineIndex pointing to the line that justifies the answer. Exactly 4 option strings per question.
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val arr = obj.optJSONArray("questions") ?: JSONArray()
        val maxIdx = (pageLines.size - 1).coerceAtLeast(0)
        return (0 until arr.length()).mapNotNull { i ->
            val q = arr.optJSONObject(i) ?: return@mapNotNull null
            val opts = q.optJSONArray("options").toStringList()
            if (opts.size < 4) return@mapNotNull null
            PageQuizQuestion(
                questionText = q.optString("questionText"),
                questionType = q.optString("questionType", "MCQ"),
                options = opts.take(4),
                correctOption = q.optString("correctOption", "A").trim().uppercase().take(1).ifBlank { "A" },
                explanation = q.optString("explanation"),
                sourceLineIndex = q.optInt("sourceLineIndex", 0).coerceIn(0, maxIdx),
                trapHint = q.optString("trapHint"),
            )
        }
    }

    // 8. 5-Minute Rapid Audio Revision Podcast Script
    suspend fun generatePodcastScript(
        topicTitle: String,
        pageLines: List<String>,
        language: TeachingLanguage,
    ): PodcastScript {
        val prompt = """
You are Prof. NEET hosting a crisp, energetic, screen-free 3–5 minute Rapid Audio Revision episode for a NEET-UG aspirant.
${languageDirective(language)}

${contextSnippet(topicTitle, pageLines)}

Write a continuous natural narration covering: Core intuition → High-yield facts/formulas → Most dangerous exceptions → 2 catchy memory hooks → Final rapid-fire recap.
DO NOT include markdown asterisks, hashtags, bullet symbols, or stage directions like [music] in spokenScript — make it pure clean speech for Android Text-to-Speech.

Return ONLY valid JSON:
{
  "title": "engaging episode title",
  "durationLabel": "~3 min",
  "spokenScript": "complete clean audio narration (220-400 words)",
  "keyTakeaways": ["takeaway 1", "takeaway 2", "takeaway 3", "takeaway 4"]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        return PodcastScript(
            title = obj.optString("title", "Rapid Recap: $topicTitle"),
            durationLabel = obj.optString("durationLabel", "~3 min"),
            spokenScript = obj.optString("spokenScript"),
            keyTakeaways = obj.optJSONArray("keyTakeaways").toStringList(),
        )
    }

    // 9. Timed NEET Mini-Mock Test Generator (+4 / -1)
    suspend fun generateMockTest(
        subject: NeetSubject,
        questionCount: Int,
        chapterFocus: String,
        language: TeachingLanguage,
    ): List<MockQuestion> {
        val count = questionCount.coerceIn(5, 20)
        val subjScope = if (subject == NeetSubject.GENERAL) {
            "Mix Physics, Chemistry, and Biology proportionally (like NEET-UG)."
        } else {
            "Focus strictly on ${subject.label}."
        }
        val focusClause = if (chapterFocus.isNotBlank()) "Chapter focus: $chapterFocus." else "Pick high-yield NCERT Class 11 & 12 chapters."
        val prompt = """
You are NTA's senior NEET-UG question paper setter. Generate exactly $count original, challenging, trap-rich NEET-UG questions.
$subjScope $focusClause
Mix MCQ, Assertion-Reason, and Statement I & II formats.
${languageDirective(language)}

Return ONLY valid JSON:
{
  "questions": [
    {
      "subject": "PHYSICS | CHEMISTRY | BIOLOGY",
      "chapter": "NCERT chapter name",
      "questionType": "MCQ | ASSERTION_REASON | STATEMENT",
      "questionText": "complete question",
      "optionA": "string",
      "optionB": "string",
      "optionC": "string",
      "optionD": "string",
      "correctOption": "A",
      "explanation": "concise exact reasoning",
      "trapNote": "1-line examiner trap"
    }
  ]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val arr = obj.optJSONArray("questions") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val q = arr.optJSONObject(i) ?: return@mapNotNull null
            MockQuestion(
                index = i,
                subject = NeetSubject.fromRaw(q.optString("subject", if (subject == NeetSubject.GENERAL) "BIOLOGY" else subject.name)),
                chapter = q.optString("chapter", "NCERT"),
                questionType = DrillQuestionType.fromRaw(q.optString("questionType", "MCQ")),
                questionText = q.optString("questionText"),
                optionA = q.optString("optionA"),
                optionB = q.optString("optionB"),
                optionC = q.optString("optionC"),
                optionD = q.optString("optionD"),
                correctOption = q.optString("correctOption", "A").trim().uppercase().take(1).ifBlank { "A" },
                explanation = q.optString("explanation"),
                trapNote = q.optString("trapNote"),
            )
        }
    }

    // 9b. Year-wise & Syllabus-Scoped PYQ-Pattern Mock Test (+4 / -1)
    suspend fun generatePyqMockTest(
        subject: NeetSubject,
        questionCount: Int,
        chapterFocus: String,
        pyqYearLabel: String,
        language: TeachingLanguage,
    ): List<MockQuestion> {
        val count = questionCount.coerceIn(5, 20)
        val subjScope = if (subject == NeetSubject.GENERAL) {
            "Mix Physics, Chemistry, and Biology proportionally like NEET-UG."
        } else {
            "Focus strictly on ${subject.label}."
        }
        val focusClause = if (chapterFocus.isNotBlank()) {
            "ONLY ask questions from these selected Class 11 & 12 chapters: $chapterFocus."
        } else {
            "Pick high-yield NCERT Class 11 & 12 chapters."
        }
        val prompt = """
You are NTA's senior NEET-UG question paper setter creating a PYQ-pattern practice test modeled strictly on NEET-UG $pyqYearLabel style, difficulty, and NCERT framing.
$subjScope
$focusClause
Clearly reflect NEET $pyqYearLabel pattern (MCQ, Assertion-Reason, Statement I & II, Match/Numerical style). Mention the approximate pattern year tag inside trapNote or chapter (do NOT fabricate fake official question serial numbers).
${languageDirective(language)}

Return ONLY valid JSON:
{
  "questions": [
    {
      "subject": "PHYSICS | CHEMISTRY | BIOLOGY",
      "chapter": "NCERT chapter name",
      "questionType": "MCQ | ASSERTION_REASON | STATEMENT",
      "questionText": "complete NEET PYQ-pattern question",
      "optionA": "string",
      "optionB": "string",
      "optionC": "string",
      "optionD": "string",
      "correctOption": "A",
      "explanation": "clear NCERT reasoning",
      "trapNote": "1-line PYQ trap pattern"
    }
  ]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val arr = obj.optJSONArray("questions") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val q = arr.optJSONObject(i) ?: return@mapNotNull null
            MockQuestion(
                index = i,
                subject = NeetSubject.fromRaw(q.optString("subject", if (subject == NeetSubject.GENERAL) "BIOLOGY" else subject.name)),
                chapter = q.optString("chapter", "NCERT"),
                questionType = DrillQuestionType.fromRaw(q.optString("questionType", "MCQ")),
                questionText = q.optString("questionText"),
                optionA = q.optString("optionA"),
                optionB = q.optString("optionB"),
                optionC = q.optString("optionC"),
                optionD = q.optString("optionD"),
                correctOption = q.optString("correctOption", "A").trim().uppercase().take(1).ifBlank { "A" },
                explanation = q.optString("explanation"),
                trapNote = q.optString("trapNote"),
            )
        }
    }

    // 9c. Convert attached NTA / PYQ PDF OCR text directly into interactive +4 / -1 Mock MCQs
    suspend fun generateMockFromPdfText(
        pdfName: String,
        extractedPdfText: String,
        questionCount: Int,
        language: TeachingLanguage,
    ): List<MockQuestion> {
        val count = questionCount.coerceIn(5, 15)
        val clipped = extractedPdfText.take(6500)
        val prompt = """
You are converting a student's attached official NEET PYQ PDF ("$pdfName") into an interactive +4/-1 MCQ test.
Extract up to $count REAL multiple-choice questions faithfully from the scanned PDF text below (if fewer complete MCQs appear on those pages, extract all complete ones and do NOT skip options). Preserve the scientific numbers, units, and exact question meaning. If an answer key isn't printed on those pages, compute the verified NCERT answer and explain it clearly.
${languageDirective(language)}

SCANNED PYQ PDF TEXT:
$clipped

Return ONLY valid JSON:
{
  "questions": [
    {
      "subject": "PHYSICS | CHEMISTRY | BIOLOGY",
      "chapter": "best matching NCERT chapter",
      "questionType": "MCQ | ASSERTION_REASON | STATEMENT",
      "questionText": "question text from PDF",
      "optionA": "option A text",
      "optionB": "option B text",
      "optionC": "option C text",
      "optionD": "option D text",
      "correctOption": "A",
      "explanation": "clear NCERT step-by-step solution",
      "trapNote": "1-line trap or formula note"
    }
  ]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val arr = obj.optJSONArray("questions") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val q = arr.optJSONObject(i) ?: return@mapNotNull null
            val qText = q.optString("questionText").trim()
            if (qText.isBlank()) return@mapNotNull null
            MockQuestion(
                index = i,
                subject = NeetSubject.fromRaw(q.optString("subject", "BIOLOGY")),
                chapter = q.optString("chapter", pdfName),
                questionType = DrillQuestionType.fromRaw(q.optString("questionType", "MCQ")),
                questionText = qText,
                optionA = q.optString("optionA"),
                optionB = q.optString("optionB"),
                optionC = q.optString("optionC"),
                optionD = q.optString("optionD"),
                correctOption = q.optString("correctOption", "A").trim().uppercase().take(1).ifBlank { "A" },
                explanation = q.optString("explanation"),
                trapNote = q.optString("trapNote"),
            )
        }
    }

    // 10. Mock Test AI Post-Mortem Report
    suspend fun generateMockPostMortem(
        session: MockTestSession,
        language: TeachingLanguage,
    ): MockPostMortem {
        val summaryLines = session.questions.joinToString("\n") { q ->
            val ans = session.selectedAnswers[q.index] ?: "SKIPPED"
            val status = when {
                ans == "SKIPPED" -> "SKIP"
                ans == q.correctOption -> "CORRECT"
                else -> "WRONG"
            }
            "${q.subject.shortLabel} | ${q.chapter} | $status"
        }
        val prompt = """
You are Prof. NEET reviewing a student's completed timed NEET mock test (+4 / -1 scheme).
${languageDirective(language)}

Score: ${session.scoreMarks}/${session.maxMarks} (Correct: ${session.correctCount}, Wrong: ${session.wrongCount}, Skipped: ${session.skippedCount})
Time per subject (seconds): ${session.timeSpentPerSubjectSec}
Results:
$summaryLines

Return ONLY valid JSON:
{
  "headline": "sharp encouraging performance verdict",
  "strongestArea": "best subject/chapter pattern",
  "weakestArea": "highest-priority weakness costing marks",
  "next48HourPlan": "3 concrete actionable study steps for the next 48 hours",
  "examTemperamentTip": "1 advice on negative-marking control & pacing"
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        return MockPostMortem(
            headline = obj.optString("headline"),
            strongestArea = obj.optString("strongestArea"),
            weakestArea = obj.optString("weakestArea"),
            next48HourPlan = obj.optString("next48HourPlan"),
            examTemperamentTip = obj.optString("examTemperamentTip"),
        )
    }

    // 11. Step-by-Step Numerical Coach (Hint 1 -> Hint 2 -> Derivation)
    suspend fun coachNumerical(
        problemText: String,
        attachedBitmap: Bitmap?,
        language: TeachingLanguage,
    ): NumericalCoachResult {
        val prompt = """
You are Prof. NEET acting as a guided Physics & Physical Chemistry Numerical Coach.
Do NOT jump straight to the final number in Hint 1 or Hint 2 — train the student to solve fast!
${languageDirective(language)}

PROBLEM: "${problemText.ifBlank { "Read the attached numerical problem photo carefully." }}"

Return ONLY valid JSON:
{
  "topic": "chapter & concept name",
  "givenData": "extracted knowns with SI units",
  "hint1Formula": "which core formula/law to pick and why (no final answer yet)",
  "hint2UnitSignTrap": "unit conversion, sign convention, vector/ratio trap to watch out for (still no final answer)",
  "stepByStepDerivation": "clean numbered step-by-step substitution and calculation",
  "finalAnswer": "exact numerical answer with correct SI unit",
  "quickSanityCheck": "1-line dimensional or limiting-case sanity check"
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt, attachedBitmap))
        return NumericalCoachResult(
            topic = obj.optString("topic", "Numerical Problem"),
            givenData = obj.optString("givenData"),
            hint1Formula = obj.optString("hint1Formula"),
            hint2UnitSignTrap = obj.optString("hint2UnitSignTrap"),
            stepByStepDerivation = obj.optString("stepByStepDerivation"),
            finalAnswer = obj.optString("finalAnswer"),
            quickSanityCheck = obj.optString("quickSanityCheck"),
        )
    }

    // 12. Diagram Labeling & Function Quiz
    suspend fun createDiagramQuiz(
        attachedBitmap: Bitmap,
        userNote: String,
        language: TeachingLanguage,
    ): DiagramQuizPack {
        val prompt = """
You are Prof. NEET examining this NCERT Biology/Chemistry/Physics diagram photo.
Identify the diagram and generate 4 interactive labeling & function quiz questions so the student masters every part.
${languageDirective(language)}
${if (userNote.isNotBlank()) "Student note: $userNote" else ""}

Return ONLY valid JSON:
{
  "diagramTitle": "name of diagram",
  "overview": "1-2 sentence overview of what this diagram shows",
  "questions": [
    {
      "partPrompt": "specific visual/positional question asking the student to identify a part or state its function",
      "expectedLabelOrFunction": "exact NCERT label and/or function",
      "explanation": "clear concise explanation",
      "neetFact": "1 high-yield NEET exam fact linked to this part"
    }
  ]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt, attachedBitmap))
        val arr = obj.optJSONArray("questions") ?: JSONArray()
        val qs = (0 until arr.length()).mapNotNull { i ->
            val q = arr.optJSONObject(i) ?: return@mapNotNull null
            DiagramQuizQuestion(
                partPrompt = q.optString("partPrompt"),
                expectedLabelOrFunction = q.optString("expectedLabelOrFunction"),
                explanation = q.optString("explanation"),
                neetFact = q.optString("neetFact"),
            )
        }
        return DiagramQuizPack(
            diagramTitle = obj.optString("diagramTitle", "NCERT Diagram"),
            overview = obj.optString("overview"),
            questions = qs,
        )
    }

    suspend fun gradeDiagramAnswer(
        question: DiagramQuizQuestion,
        studentAnswer: String,
        language: TeachingLanguage,
    ): DiagramGradeResult {
        val prompt = """
Grade a NEET student's diagram quiz answer fairly and strictly against NCERT terminology.
${languageDirective(language)}

QUESTION: "${question.partPrompt}"
EXPECTED: "${question.expectedLabelOrFunction}"
STUDENT ANSWER: "$studentAnswer"

Return ONLY valid JSON:
{
  "isCorrect": true,
  "scoreText": "Correct / Almost / Needs Revision",
  "feedback": "1-2 encouraging crisp sentences explaining why and highlighting the exact NCERT label"
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        return DiagramGradeResult(
            isCorrect = obj.optBoolean("isCorrect", false),
            scoreText = obj.optString("scoreText", "Checked"),
            feedback = obj.optString("feedback"),
        )
    }

    // 12. Formula & Named Reaction Pocket Vault AI Expander
    suspend fun generateVaultCards(
        query: String,
        subject: NeetSubject,
        language: TeachingLanguage,
    ): List<VaultCardItem> {
        val subjLabel = if (subject == NeetSubject.GENERAL) "Physics/Chemistry/Biology" else subject.label
        val prompt = """
You are Prof. NEET creating 5 pocket-revision cheat cards (formulas, named reactions, or high-yield NCERT values/ratios) for: "$query" ($subjLabel).
${languageDirective(language)}

Return ONLY valid JSON:
{
  "cards": [
    {
      "title": "short formula or reaction name",
      "subject": "PHYSICS | CHEMISTRY | BIOLOGY",
      "kind": "FORMULA | REACTION | HIGH_YIELD_FACT",
      "chapter": "NCERT chapter name",
      "expression": "exact formula or balanced reaction equation",
      "unitsOrReagent": "SI unit, catalyst, reagent, or key NCERT constant",
      "trick": "1-line crisp memory hook",
      "trapNote": "1-line NEET exam trap warning"
    }
  ]
}
""".trimIndent()
        val obj = parseJsonObject(callJson(prompt))
        val arr = obj.optJSONArray("cards") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val c = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = c.optString("title").trim()
            val expr = c.optString("expression").trim()
            if (title.isBlank() || expr.isBlank()) return@mapNotNull null
            val subj = NeetSubject.fromRaw(c.optString("subject").trim().uppercase())
            val kind = when (c.optString("kind").trim().uppercase()) {
                "REACTION" -> VaultEntryKind.REACTION
                "HIGH_YIELD_FACT" -> VaultEntryKind.HIGH_YIELD_FACT
                else -> VaultEntryKind.FORMULA
            }
            VaultCardItem(
                id = "ai_${System.currentTimeMillis()}_$i",
                title = title,
                subject = if (subj == NeetSubject.GENERAL) NeetSubject.CHEMISTRY else subj,
                kind = kind,
                chapter = c.optString("chapter", query),
                expression = expr,
                unitsOrReagent = c.optString("unitsOrReagent"),
                trick = c.optString("trick"),
                trapNote = c.optString("trapNote"),
            )
        }
    }
}
