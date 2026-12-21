package com.example.data

enum class ErrorCategory(val label: String, val shortLabel: String) {
    CONCEPT_GAP("Concept Gap", "Concept"),
    SILLY_MISTAKE("Silly Mistake", "Silly"),
    FORMULA_FORGOT("Formula Forgot", "Formula"),
    TIME_PRESSURE("Time Pressure", "Time");

    companion object {
        fun fromRaw(raw: String?): ErrorCategory? =
            entries.firstOrNull { it.name == raw }
    }
}

/**
 * Scientific 1 → 3 → 7 → 21 day Spaced Repetition item stored locally.
 * Automatically created when saving traps/flashcards or getting a question wrong.
 */
data class SpacedReviewItem(
    val id: String,
    val title: String,
    val subject: NeetSubject,
    val chapter: String,
    val prompt: String,
    val answer: String,
    val trick: String = "",
    val intervalStep: Int = 0, // 0 -> 1d, 1 -> 3d, 2 -> 7d, 3 -> 21d, 4 -> Mastered
    val nextDueEpochMs: Long,
    val reviewCount: Int = 0,
) {
    val intervalDays: Int
        get() = SPACED_INTERVALS.getOrElse(intervalStep.coerceIn(0, SPACED_INTERVALS.lastIndex)) { 21 }

    val isDue: Boolean
        get() = nextDueEpochMs <= System.currentTimeMillis() && intervalStep < 4

    companion object {
        val SPACED_INTERVALS = listOf(1, 3, 7, 21)
    }
}

data class DailyMissionState(
    val dateKey: String,
    val readPdfDone: Boolean = false,
    val practiceMcqsDone: Boolean = false,
    val spacedReviewDone: Boolean = false,
    val flowchartOrTrickDone: Boolean = false,
    val dailyStreakDays: Int = 0,
    val lastCompletedDateKey: String = "",
) {
    val completedCount: Int
        get() = listOf(readPdfDone, practiceMcqsDone, spacedReviewDone, flowchartOrTrickDone).count { it }
}

data class FlowchartNode(
    val stepNumber: Int,
    val title: String,
    val shortFact: String,
    val detailExplanation: String,
    val connectorLabel: String = "",
    val isTrapNode: Boolean = false,
)

data class RevisionFlowchart(
    val topicTitle: String,
    val overview: String,
    val nodes: List<FlowchartNode>,
)

data class MnemonicItem(
    val title: String,
    val mnemonicLine: String,
    val decoding: String,
    val ncertLink: String,
)

data class FlashcardItem(
    val front: String,
    val back: String,
    val trick: String = "",
)

data class MnemonicsPack(
    val topicTitle: String,
    val mnemonics: List<MnemonicItem>,
    val flashcards: List<FlashcardItem>,
)

data class CheatSheetSection(
    val heading: String,
    val bullets: List<String>,
)

data class OnePageCheatSheet(
    val topicTitle: String,
    val goldenSummary: String,
    val formulasAndReactions: List<CheatSheetSection>,
    val exceptionsAndNumbers: List<String>,
    val scientistsAndYears: List<String>,
)

data class DepthLadderResult(
    val topicLine: String,
    val level1Analogy: String,
    val level2NcertLogic: String,
    val level3RankerTrap: String,
    val spokenScript: String,
)

data class FeynmanEvaluation(
    val scoreOutOf10: Int,
    val verdict: String,
    val whatYouGotRight: String,
    val missedNcertPoints: String,
    val topperPolishLine: String,
    val spokenFeedback: String,
)

data class PageTrapAlert(
    val lineIndex: Int,
    val triggerWord: String,
    val quotedExcerpt: String,
    val whyItTraps: String,
    val safeRule: String,
)

data class PageQuizQuestion(
    val questionText: String,
    val questionType: String,
    val options: List<String>,
    val correctOption: String,
    val explanation: String,
    val sourceLineIndex: Int,
    val trapHint: String,
)

data class PodcastScript(
    val title: String,
    val durationLabel: String,
    val spokenScript: String,
    val keyTakeaways: List<String>,
)

data class MockQuestion(
    val index: Int,
    val subject: NeetSubject,
    val chapter: String,
    val questionType: DrillQuestionType,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctOption: String,
    val explanation: String,
    val trapNote: String,
)

data class MockTestSession(
    val id: String,
    val title: String,
    val totalMinutes: Int,
    val questions: List<MockQuestion>,
    val selectedAnswers: Map<Int, String> = emptyMap(),
    val flaggedIndices: Set<Int> = emptySet(),
    val timeSpentPerSubjectSec: Map<NeetSubject, Long> = emptyMap(),
    val remainingSeconds: Long = totalMinutes * 60L,
    val submitted: Boolean = false,
) {
    val correctCount: Int
        get() = questions.count { q -> selectedAnswers[q.index] == q.correctOption }

    val wrongCount: Int
        get() = questions.count { q ->
            val ans = selectedAnswers[q.index]
            ans != null && ans != q.correctOption
        }

    val skippedCount: Int
        get() = (questions.size - correctCount - wrongCount).coerceAtLeast(0)

    val scoreMarks: Int
        get() = (correctCount * 4) - wrongCount

    val maxMarks: Int
        get() = questions.size * 4
}

data class MockPostMortem(
    val headline: String,
    val strongestArea: String,
    val weakestArea: String,
    val next48HourPlan: String,
    val examTemperamentTip: String,
)

data class NumericalCoachResult(
    val topic: String,
    val givenData: String,
    val hint1Formula: String,
    val hint2UnitSignTrap: String,
    val stepByStepDerivation: String,
    val finalAnswer: String,
    val quickSanityCheck: String,
)

data class DiagramQuizQuestion(
    val partPrompt: String,
    val expectedLabelOrFunction: String,
    val explanation: String,
    val neetFact: String,
)

data class DiagramQuizPack(
    val diagramTitle: String,
    val overview: String,
    val questions: List<DiagramQuizQuestion>,
)

data class DiagramGradeResult(
    val isCorrect: Boolean,
    val scoreText: String,
    val feedback: String,
)

data class MockHistorySummary(
    val id: String,
    val title: String,
    val scoreMarks: Int,
    val maxMarks: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val skippedCount: Int,
    val timestampMs: Long,
)
