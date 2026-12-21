package com.example.util

/**
 * Recognizes natural voice or typed commands inside the PDF Audio Reader so students can
 * switch between continuous book audio reading and AI explanation hands-free while still
 * allowing normal cross-questions and conversations on the currently open PDF page.
 */
sealed interface ReaderVoiceCommand {
    data object ReadBookOnly : ReaderVoiceCommand
    data object ReadExactPage : ReaderVoiceCommand
    data object ExplainCurrent : ReaderVoiceCommand
    data object PauseHere : ReaderVoiceCommand
    data object ResumeReading : ReaderVoiceCommand
    data class StopAtLine(val lineNumber: Int) : ReaderVoiceCommand
    data object NextPage : ReaderVoiceCommand
    data object PreviousPage : ReaderVoiceCommand
    data class CrossQuestion(val question: String) : ReaderVoiceCommand
}

private val READ_ONLY_PATTERNS = listOf(
    "sirf read",
    "only read",
    "read only",
    "read book only",
    "explain mat",
    "mat samjh",
    "no explain",
    "don't explain",
    "dont explain",
    "do not explain",
    "without explain",
    "bina samjh",
    "sirf book",
    "sirf padh",
    "puri book",
    "poori book",
    "read the book",
    "just read",
    "audio me sunao",
    "audio mein sunao",
    "read karke sunao",
    "keval padh",
    "सिर्फ पढ़",
    "सिर्फ रीड",
    "एक्सप्लेन मत",
    "मत समझ",
    "बिना समझ",
    "पूरी बुक",
    "केवल पढ़",
)

private val READ_EXACT_PAGE_PATTERNS = listOf(
    "pura page",
    "poora page",
    "page padh",
    "read this page",
    "read page",
    "full page",
    "whole page",
    "same to same",
    "exact line",
    "line by line",
    "line wise",
    "screen par",
    "screen per",
    "jo likha",
    "पूरा पेज",
    "इस पेज को पढ़",
    "पेज पढ़",
    "लाइन बाय लाइन",
    "सेम टू सेम",
)

private val EXPLAIN_NOW_PATTERNS = listOf(
    "explain karo",
    "explain this",
    "explain it",
    "explain please",
    "samjhao",
    "samjha do",
    "iska matlab",
    "meaning batao",
    "concept batao",
    "concept samjh",
    "detail mein",
    "deep explain",
    "समझाओ",
    "समझा दो",
    "मतलब बताओ",
    "एक्सप्लेन करो",
    "इसका अर्थ",
)

private val NEXT_PAGE_PATTERNS = listOf(
    "next page",
    "agla page",
    "agle page",
    "अगला पेज",
)

private val PREV_PAGE_PATTERNS = listOf(
    "previous page",
    "pichla page",
    "pichhla page",
    "पिछला पेज",
)

private val PAUSE_HERE_PATTERNS = listOf(
    "ruko",
    "ruk jao",
    "yahi ruko",
    "yahin ruko",
    "stop here",
    "pause here",
    "stop audio",
    "pause audio",
    "hold on",
    "wait here",
    "pause",
    "stop",
    "रुको",
    "रुक जाओ",
    "यहीं रुको",
    "पॉज",
    "बंद करो",
)

private val RESUME_PATTERNS = listOf(
    "aage badho",
    "aage padho",
    "continue reading",
    "resume reading",
    "continue",
    "resume",
    "next line",
    "agli line",
    "agla line",
    "आगे बढ़ो",
    "आगे पढ़ो",
    "अगली लाइन",
    "जारी रखो",
)

private val STOP_AT_LINE_REGEX = Regex(
    """(?:line|लाइन)\s*(?:no\.?|number|नंबर)?\s*(\d{1,3})""",
    RegexOption.IGNORE_CASE,
)

fun parseReaderVoiceCommand(rawInput: String): ReaderVoiceCommand {
    val clean = rawInput.trim()
    if (clean.isBlank()) return ReaderVoiceCommand.CrossQuestion("")
    val lower = clean.lowercase()

    // Explicit line jump/stop command without a full question (e.g., "line 5 par ruko", "line 3")
    if (clean.length <= 45 && !lower.contains("?")) {
        val lineMatch = STOP_AT_LINE_REGEX.find(clean)
        val wantsQuestion = lower.contains("why") || lower.contains("kyu") ||
            lower.contains("kyon") || lower.contains("meaning") ||
            lower.contains("matlab") || lower.contains("explain") ||
            lower.contains("samjh") || lower.contains("kya") ||
            lower.contains("kaise") || lower.contains("how")
        if (lineMatch != null && !wantsQuestion) {
            val number = lineMatch.groupValues[1].toIntOrNull()
            if (number != null && number > 0) {
                return ReaderVoiceCommand.StopAtLine(number)
            }
        }
    }

    // Pure navigation commands (only when short so real questions aren't misrouted)
    if (clean.length <= 45) {
        if (NEXT_PAGE_PATTERNS.any { lower.contains(it) }) return ReaderVoiceCommand.NextPage
        if (PREV_PAGE_PATTERNS.any { lower.contains(it) }) return ReaderVoiceCommand.PreviousPage
    }

    // Short pause/stop commands (e.g. "ruko", "pause", "yahi ruko")
    if (clean.length <= 32 && !lower.contains("?") && PAUSE_HERE_PATTERNS.any { lower == it || lower.contains(it) }) {
        val hasRealDoubt = lower.contains("kyu") || lower.contains("why") ||
            lower.contains("kaise") || lower.contains("how") ||
            lower.contains("kya") || lower.contains("what") ||
            lower.contains("meaning") || lower.contains("matlab")
        if (!hasRealDoubt) {
            return ReaderVoiceCommand.PauseHere
        }
    }

    // Short resume/continue commands
    if (clean.length <= 32 && !lower.contains("?") && RESUME_PATTERNS.any { lower == it || lower.contains(it) }) {
        return ReaderVoiceCommand.ResumeReading
    }

    // Explicit "read only / don't explain" command takes priority over "explain"
    if (READ_ONLY_PATTERNS.any { lower.contains(it) }) {
        return ReaderVoiceCommand.ReadBookOnly
    }

    // "pura page padho / read this page / line by line / same to same" starts verbatim line-by-line reading
    if (clean.length <= 90 && READ_EXACT_PAGE_PATTERNS.any { lower.contains(it) } && !lower.contains("?")) {
        return ReaderVoiceCommand.ReadExactPage
    }

    // Short standalone "explain karo / samjhao" commands switch to Explain mode;
    // longer specific questions (e.g., "why is mitochondria double membraned, samjhao") go to CrossQuestion.
    if (clean.length <= 50 && EXPLAIN_NOW_PATTERNS.any { lower.contains(it) } && !lower.contains("?") && !lower.contains("kyu") && !lower.contains("why") && !lower.contains("kaise") && !lower.contains("how")) {
        return ReaderVoiceCommand.ExplainCurrent
    }

    return ReaderVoiceCommand.CrossQuestion(clean)
}
