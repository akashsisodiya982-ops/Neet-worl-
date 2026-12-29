package com.example.data

/**
 * Holds an optional NCERT chapter, topic, and/or locally extracted PDF page range
 * connected directly inside AI Mentor Chat so students can cross-question and study
 * that exact section with Prof. NEET.
 */
data class MentorNcertContext(
    val subject: NeetSubject? = null,
    val classLevel: Int? = null,
    val chapter: NcertChapterItem? = null,
    val topic: String = "",
    val pdfUri: String? = null,
    val pdfName: String? = null,
    val pageNumber: Int = 1,
    val endPageNumber: Int = 1,
    val totalPages: Int = 0,
    val extractedText: String = "",
    val lineCount: Int = 0,
    val detectedHindi: Boolean = false,
    val isExtracting: Boolean = false,
    val extractionError: String? = null,
) {
    val hasPdfText: Boolean
        get() = extractedText.isNotBlank()

    val isActive: Boolean
        get() = subject != null || classLevel != null || chapter != null || pdfUri != null || topic.isNotBlank() || hasPdfText

    val effectiveSubject: NeetSubject?
        get() = chapter?.subject?.takeIf { it != NeetSubject.GENERAL } ?: subject?.takeIf { it != NeetSubject.GENERAL }

    val effectiveClassLevel: Int?
        get() = chapter?.classLevel ?: classLevel?.takeIf { it == 11 || it == 12 }

    val pageLabel: String
        get() {
            val start = pageNumber.coerceAtLeast(1)
            val end = endPageNumber.coerceAtLeast(start)
            return if (start == end) "Page $start" else "Pages $start–$end"
        }

    val shortBadgeLabel: String
        get() = when {
            chapter != null && hasPdfText -> "Class ${chapter.classLevel} ${chapter.subject.shortLabel} Ch ${chapter.chapterNo} • $pageLabel"
            chapter != null && topic.isNotBlank() -> "Class ${chapter.classLevel} ${chapter.subject.shortLabel} Ch ${chapter.chapterNo} • ${topic.take(14)}"
            chapter != null -> "Class ${chapter.classLevel} ${chapter.subject.shortLabel} • Ch ${chapter.chapterNo}"
            hasPdfText -> "${pdfName?.removeSuffix(".pdf")?.take(16) ?: "NCERT PDF"} • $pageLabel"
            pdfUri != null -> pdfName?.removeSuffix(".pdf")?.take(22) ?: "NCERT PDF"
            effectiveSubject != null && effectiveClassLevel != null -> "Class $effectiveClassLevel • ${effectiveSubject!!.label}"
            effectiveSubject != null -> effectiveSubject!!.label
            effectiveClassLevel != null -> "Class $effectiveClassLevel NCERT"
            else -> topic.take(24)
        }

    val detailSubtitle: String
        get() = buildString {
            if (chapter != null) {
                append("Class ${chapter.classLevel} ${chapter.subject.label} • Ch ${chapter.chapterNo}: ${chapter.title}")
            } else {
                if (effectiveClassLevel != null) append("Class $effectiveClassLevel")
                if (effectiveSubject != null) {
                    if (isNotEmpty()) append(" • ")
                    append(effectiveSubject!!.label)
                }
                if (!pdfName.isNullOrBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(pdfName)
                }
            }
            if (hasPdfText) {
                if (isNotEmpty()) append(" • ")
                append("$pageLabel ($lineCount lines)")
                if (detectedHindi) append(" • HI")
            }
            if (topic.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append("Topic: ${topic.take(48)}")
            }
        }

    /**
     * Builds a clean, token-safe grounding block injected into Prof. NEET chat requests
     * while avoiding verbatim reproduction of copyrighted textbook pages.
     */
    fun promptContextBlock(): String {
        if (!isActive) return ""
        return buildString {
            appendLine("[CONNECTED NCERT STUDY CONTEXT — STAY STRICTLY GROUNDED HERE]")
            if (chapter != null) {
                appendLine("Book Reference: NCERT Class ${chapter.classLevel} ${chapter.subject.label}, ${chapter.bookPart}, Chapter ${chapter.chapterNo}: ${chapter.title} (Unit: ${chapter.unitName})")
                appendLine("Known Chapter Trap Hint: ${chapter.trapHint}")
            } else if (effectiveSubject != null || effectiveClassLevel != null) {
                val clsText = effectiveClassLevel?.let { "Class $it " } ?: "Class 11 & 12 "
                val subjText = effectiveSubject?.label ?: "PCB"
                appendLine("Selected NCERT Scope: $clsText$subjText")
            }
            if (topic.isNotBlank()) {
                appendLine("Student's Focus Topic / Instruction: ${topic.trim().take(240)}")
            }
            if (!pdfName.isNullOrBlank() || hasPdfText) {
                appendLine("Attached PDF: ${pdfName ?: "Student NCERT PDF"} ($pageLabel${if (totalPages > 0) " of $totalPages" else ""})")
            }
            if (hasPdfText) {
                val clipped = extractedText.trim().take(5200)
                appendLine("On-Device Extracted Text From Student's Own NCERT Copy:")
                appendLine("\"\"\"")
                appendLine(clipped)
                appendLine("\"\"\"")
                if (extractedText.length > 5200) {
                    appendLine("(Note: Remaining lines trimmed to keep replies fast.)")
                }
            }
            appendLine("GROUNDING RULES:")
            appendLine("- Answer and cross-question strictly based on the connected NCERT chapter/page/topic above.")
            appendLine("- Explain concepts in fresh, easy teacher wording — do NOT dump verbatim copyrighted paragraphs.")
            appendLine("- Never invent NCERT page numbers or fake quotes outside what is shown above.")
            appendLine("- Follow whatever style the student requests (explain simply, cross-question, quiz, traps, notes, Hindi/Hinglish/English).")
        }.trim()
    }
}

data class NcertQuickPrompt(
    val label: String,
    val prompt: String,
)

object MentorNcertPrompts {
    val chips: List<NcertQuickPrompt> = listOf(
        NcertQuickPrompt(
            label = "Explain simply",
            prompt = "Explain this connected NCERT page/chapter/topic from absolute basics using simple real-life examples and clear structure.",
        ),
        NcertQuickPrompt(
            label = "Cross-question me",
            prompt = "Start a cross-questioning session strictly from this connected NCERT page/topic. Ask Q1 (NEET-level) and wait for my answer before explaining or asking Q2.",
        ),
        NcertQuickPrompt(
            label = "NEET traps",
            prompt = "List the most dangerous NEET examiner traps, exceptions, and Assertion-Reason twists hidden inside this connected NCERT section.",
        ),
        NcertQuickPrompt(
            label = "Short notes",
            prompt = "Create crisp high-yield revision notes and 10-second memory tricks covering every important point in this connected NCERT section.",
        ),
        NcertQuickPrompt(
            label = "Hindi + Eng terms",
            prompt = "Explain this connected NCERT section in easy Hinglish while keeping scientific NCERT terms in standard English.",
        ),
    )
}
