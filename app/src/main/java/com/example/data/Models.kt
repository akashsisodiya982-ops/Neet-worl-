package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TeachingLanguage(val displayLabel: String, val shortLabel: String) {
    ENGLISH("English", "EN"),
    HINDI("हिन्दी (Hindi)", "HI"),
    HINGLISH("Hinglish", "HI-EN");

    companion object {
        fun fromRaw(raw: String?): TeachingLanguage =
            entries.firstOrNull { it.name == raw } ?: ENGLISH
    }
}

/**
 * Any-language voice & AI explanation configuration for the NCERT Audio Reader.
 * Supports built-in English, Hinglish, major Indian languages, and custom world languages.
 */
data class ReaderVoiceLanguage(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val bcp47Tag: String,
    val instructionHint: String,
) {
    companion object {
        val ENGLISH = ReaderVoiceLanguage(
            id = "en",
            displayName = "English",
            shortLabel = "EN",
            bcp47Tag = "en-IN",
            instructionHint = "Crisp, warm, easy-to-understand standard English.",
        )
        val HINDI = ReaderVoiceLanguage(
            id = "hi",
            displayName = "हिन्दी (Hindi)",
            shortLabel = "HI",
            bcp47Tag = "hi-IN",
            instructionHint = "Simple, natural Hindi in Devanagari script so Hindi Text-to-Speech reads it clearly. Keep formulas, chemical symbols, and essential NCERT terms clear.",
        )
        val HINGLISH = ReaderVoiceLanguage(
            id = "hi_en",
            displayName = "Hinglish",
            shortLabel = "HI-EN",
            bcp47Tag = "hi-IN",
            instructionHint = "Natural conversational Hinglish (easy spoken Hindi mixed with standard English scientific terms).",
        )
        val MARATHI = ReaderVoiceLanguage("mr", "मराठी (Marathi)", "MR", "mr-IN", "Clear, natural Marathi in Devanagari script; keep scientific symbols and essential NEET terms accurate.")
        val BENGALI = ReaderVoiceLanguage("bn", "বাংলা (Bengali)", "BN", "bn-IN", "Clear, natural Bengali script; keep scientific symbols and essential NEET terms accurate.")
        val TAMIL = ReaderVoiceLanguage("ta", "தமிழ் (Tamil)", "TA", "ta-IN", "Clear, natural Tamil script; keep scientific symbols and essential NEET terms accurate.")
        val TELUGU = ReaderVoiceLanguage("te", "తెలుగు (Telugu)", "TE", "te-IN", "Clear, natural Telugu script; keep scientific symbols and essential NEET terms accurate.")
        val GUJARATI = ReaderVoiceLanguage("gu", "ગુજરાતી (Gujarati)", "GU", "gu-IN", "Clear, natural Gujarati script; keep scientific symbols and essential NEET terms accurate.")
        val KANNADA = ReaderVoiceLanguage("kn", "ಕನ್ನಡ (Kannada)", "KN", "kn-IN", "Clear, natural Kannada script; keep scientific symbols and essential NEET terms accurate.")
        val MALAYALAM = ReaderVoiceLanguage("ml", "മലയാളം (Malayalam)", "ML", "ml-IN", "Clear, natural Malayalam script; keep scientific symbols and essential NEET terms accurate.")
        val PUNJABI = ReaderVoiceLanguage("pa", "ਪੰਜਾਬੀ (Punjabi)", "PA", "pa-IN", "Clear, natural Punjabi (Gurmukhi script); keep scientific symbols and essential NEET terms accurate.")
        val ODIA = ReaderVoiceLanguage("or", "ଓଡ଼ିଆ (Odia)", "OR", "or-IN", "Clear, natural Odia script; keep scientific symbols and essential NEET terms accurate.")
        val URDU = ReaderVoiceLanguage("ur", "اردو (Urdu)", "UR", "ur-IN", "Clear, natural Urdu script; keep scientific symbols and essential NEET terms accurate.")

        val presets: List<ReaderVoiceLanguage> = listOf(
            ENGLISH,
            HINDI,
            HINGLISH,
            MARATHI,
            BENGALI,
            TAMIL,
            TELUGU,
            GUJARATI,
            KANNADA,
            MALAYALAM,
            PUNJABI,
            ODIA,
            URDU,
        )

        fun fromTeachingLanguage(lang: TeachingLanguage): ReaderVoiceLanguage = when (lang) {
            TeachingLanguage.HINDI -> HINDI
            TeachingLanguage.HINGLISH -> HINGLISH
            TeachingLanguage.ENGLISH -> ENGLISH
        }

        fun custom(languageName: String, bcp47Tag: String = ""): ReaderVoiceLanguage {
            val clean = languageName.trim().ifBlank { "English" }
            val matched = presets.firstOrNull {
                it.displayName.equals(clean, ignoreCase = true) ||
                    it.id.equals(clean, ignoreCase = true) ||
                    (it.bcp47Tag.equals(bcp47Tag, ignoreCase = true) && bcp47Tag.isNotBlank() && it != HINGLISH)
            }
            if (matched != null) return matched
            val code = bcp47Tag.trim().ifBlank { guessBcp47(clean) }
            val short = code.substringBefore("-").uppercase().take(3).ifBlank { clean.take(2).uppercase() }
            return ReaderVoiceLanguage(
                id = "custom_${clean.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                displayName = clean,
                shortLabel = short,
                bcp47Tag = code,
                instructionHint = "Clear, natural, easy-to-understand $clean (use its native script for natural Text-to-Speech while keeping scientific formulas and NCERT symbols accurate).",
            )
        }

        private fun guessBcp47(name: String): String = when (name.lowercase()) {
            "hindi", "हिन्दी" -> "hi-IN"
            "hinglish" -> "hi-IN"
            "english" -> "en-IN"
            "marathi" -> "mr-IN"
            "bengali", "bangla" -> "bn-IN"
            "tamil" -> "ta-IN"
            "telugu" -> "te-IN"
            "gujarati" -> "gu-IN"
            "kannada" -> "kn-IN"
            "malayalam" -> "ml-IN"
            "punjabi" -> "pa-IN"
            "odia", "oriya" -> "or-IN"
            "urdu" -> "ur-IN"
            "assamese" -> "as-IN"
            "nepali" -> "ne-NP"
            "sanskrit" -> "sa-IN"
            "spanish", "espanol" -> "es-ES"
            "french", "francais" -> "fr-FR"
            "german", "deutsch" -> "de-DE"
            "japanese" -> "ja-JP"
            "korean" -> "ko-KR"
            "arabic" -> "ar-SA"
            "russian" -> "ru-RU"
            "portuguese" -> "pt-BR"
            "chinese", "mandarin" -> "zh-CN"
            else -> "en-IN"
        }
    }
}

enum class ExplanationDepth(val label: String, val sentenceHint: String) {
    SHORT("Short", "2-3 crisp sentences: direct meaning plus 1 key exam fact."),
    BALANCED("Balanced", "4-5 clear sentences: direct meaning, 1 simple example, and the key exam trap."),
    DEEP("Deep", "6-8 detailed sentences: meaning, vivid analogy, first-principles paragraph concept, and exam trap."),
}

/**
 * User-customizable behavior for the Prof. NEET PDF Audio Reader AI.
 * Persisted locally so the student's preferred style applies across every chapter.
 */
data class ProfessorVoiceSettings(
    val readLineFirst: Boolean = true,
    val avoidGreetings: Boolean = true,
    val explanationDepth: ExplanationDepth = ExplanationDepth.BALANCED,
    val customInstruction: String = "",
    val lockLanguage: Boolean = true,
    val voiceReadOnly: Boolean = false,
    val autoSyncPdfPage: Boolean = true,
    val autoAdvancePages: Boolean = true,
    val pauseAfterEachLine: Boolean = false,
)

enum class NeetSubject(val label: String, val shortLabel: String) {
    PHYSICS("Physics", "PHY"),
    CHEMISTRY("Chemistry", "CHEM"),
    BIOLOGY("Biology", "BIO"),
    GENERAL("Mixed / All", "ALL");

    companion object {
        fun fromRaw(raw: String?): NeetSubject =
            entries.firstOrNull { it.name == raw } ?: GENERAL

        val coreSubjects: List<NeetSubject> = listOf(PHYSICS, CHEMISTRY, BIOLOGY)
    }
}

enum class BookmarkKind(val label: String) {
    TRAP("Examiner Trap"),
    SHORTCUT("10-Sec Trick"),
    CONCEPT("Core Concept"),
    DOUBT("Solved Doubt");

    companion object {
        fun fromRaw(raw: String?): BookmarkKind =
            entries.firstOrNull { it.name == raw } ?: CONCEPT
    }
}

enum class DrillQuestionType(val label: String) {
    MCQ("MCQ"),
    ASSERTION_REASON("Assertion-Reason"),
    STATEMENT("Statement I & II");

    companion object {
        fun fromRaw(raw: String?): DrillQuestionType =
            entries.firstOrNull { it.name == raw } ?: MCQ
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = TeachingLanguage.ENGLISH.name,
    val targetYear: Long = 2027L,
    val questionsSolved: Long = 0L,
    val correctAnswers: Long = 0L,
    val currentStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val languageEnum: TeachingLanguage
        get() = TeachingLanguage.fromRaw(preferredLanguage)

    val accuracyPercent: Int
        get() = if (questionsSolved <= 0L) 0 else ((correctAnswers * 100L) / questionsSolved).toInt()
}

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = NeetSubject.GENERAL.name,
    val chapter: String = "",
    val language: String = TeachingLanguage.ENGLISH.name,
    val messageCount: Long = 0L,
    val lastPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val subjectEnum: NeetSubject
        get() = NeetSubject.fromRaw(subject)
    val languageEnum: TeachingLanguage
        get() = TeachingLanguage.fromRaw(language)
}

@Keep
@IgnoreExtraProperties
data class SessionMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val text: String = "",
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RevisionBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = NeetSubject.GENERAL.name,
    val chapter: String = "",
    val kind: String = BookmarkKind.CONCEPT.name,
    val content: String = "",
    val ncertRef: String? = null,
    val trick: String? = null,
    val mastered: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val subjectEnum: NeetSubject
        get() = NeetSubject.fromRaw(subject)
    val kindEnum: BookmarkKind
        get() = BookmarkKind.fromRaw(kind)
}

@Keep
@IgnoreExtraProperties
data class DrillAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = NeetSubject.BIOLOGY.name,
    val chapter: String = "",
    val questionType: String = DrillQuestionType.MCQ.name,
    val questionText: String = "",
    val selectedOption: String = "",
    val correctOption: String = "",
    val correct: Boolean = false,
    val trapNote: String = "",
    val shortcut: String = "",
    val errorCategory: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val subjectEnum: NeetSubject
        get() = NeetSubject.fromRaw(subject)
    val questionTypeEnum: DrillQuestionType
        get() = DrillQuestionType.fromRaw(questionType)
    val errorCategoryEnum: ErrorCategory?
        get() = ErrorCategory.fromRaw(errorCategory)
}

data class SyllabusChapter(
    val id: String,
    val subject: NeetSubject,
    val branch: String,
    val classLevel: Int,
    val title: String,
    val weightage: String,
    val ncertRef: String,
    val trapPreview: String,
)

data class GeneratedDrillQuestion(
    val subject: NeetSubject,
    val chapter: String,
    val questionType: DrillQuestionType,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctOption: String,
    val coreConcept: String,
    val stepByStep: String,
    val whyOthersWrong: String,
    val shortcut: String,
    val trapNote: String,
    val ncertRef: String,
)

data class DoubtBreakdownResult(
    val title: String,
    val subject: NeetSubject,
    val chapter: String,
    val coreConcept: String,
    val stepByStep: String,
    val whyOthersWrong: String,
    val topperTrick: String,
    val trapWarning: String,
    val ncertAnchor: String,
)
