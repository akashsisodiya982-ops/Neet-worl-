package com.example.data

/**
 * Defines how the NCERT Audio Reader steps through extracted PDF material.
 */
enum class ReaderStudyMode(val label: String) {
    CONCEPT_BLOCKS("Concepts"),
    LINE_BY_LINE("Line-by-Line"),
    RAW_READ("Raw Read"),
}

/**
 * Represents one coherent paragraph / concept block inside an attached PDF page,
 * anchored to exact 0-based OCR line indices [startLineIndex..endLineIndex].
 */
data class PdfConceptSegment(
    val index: Int,
    val title: String,
    val startLineIndex: Int,
    val endLineIndex: Int,
    val lines: List<String>,
    val summary: String,
    val deepConcept: String,
    val example: String,
    val trapNote: String,
    val shortcut: String,
    val spokenScript: String,
    val postQuestion: String,
    val postAnswer: String,
    val detectedLanguageName: String,
    val detectedBcp47Tag: String,
) {
    /** 1-based user-facing line range label, e.g., "Lines 1–4". */
    val lineRangeLabel: String
        get() = if (startLineIndex == endLineIndex) {
            "Line ${startLineIndex + 1}"
        } else {
            "Lines ${startLineIndex + 1}–${endLineIndex + 1}"
        }

    /** Full verbatim text of this concept/paragraph read aloud before explanation. */
    val fullParagraphText: String
        get() = lines.joinToString(" ")
}

/**
 * Complete structural analysis of a single attached PDF page.
 */
data class PdfPageAnalysis(
    val pageNumber: Int,
    val pageSummary: String,
    val segments: List<PdfConceptSegment>,
    val languageName: String,
    val bcp47Tag: String,
)

/**
 * Result of Prof. NEET evaluating a student's spoken or typed answer to a concept post-question.
 */
data class PostQuestionFeedback(
    val conceptIndex: Int,
    val studentAnswer: String,
    val isCorrect: Boolean,
    val verdict: String,
    val feedback: String,
    val spokenFeedback: String,
    val detectedLanguageName: String,
    val detectedBcp47Tag: String,
)
