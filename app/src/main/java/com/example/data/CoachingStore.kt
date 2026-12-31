package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

enum class StudentTrack(val label: String, val hindiLabel: String, val recommendedHours: Int) {
    CLASS_11("Class 11", "कक्षा 11", 5),
    CLASS_12("Class 12", "कक्षा 12", 7),
    DROPPER("Dropper / Repeater", "ड्रॉपर / रिपीटर", 10),
}

enum class MistakeReason(val label: String, val shortLabel: String) {
    CONCEPT_GAP("Concept Gap", "Concept"),
    SILLY_CALC("Silly Calculation Error", "Silly Calc"),
    MISREAD_TRAP("Misread NOT / INCORRECT", "Misread"),
    MEMORY_LAPSE("Memory / Exception Lapse", "Memory"),
    GUESSWORK("Blind Guesswork", "Guess"),
}

data class PlannerConfig(
    val track: StudentTrack = StudentTrack.DROPPER,
    val examDateEpochMs: Long = defaultExamDateMs(2027),
    val dailyTargetHours: Int = 8,
    val missedDaysCount: Int = 0,
    val completedChapterIds: Set<String> = emptySet(),
    val lastRebalancedMs: Long = 0L,
)

data class PlannerSlot(
    val slotTitle: String,
    val timeRange: String,
    val chapterTitle: String,
    val chapterId: String,
    val subject: NeetSubject,
    val taskFocus: String,
    val isCompleted: Boolean,
)

data class MistakeEntry(
    val id: String = UUID.randomUUID().toString(),
    val subject: NeetSubject = NeetSubject.BIOLOGY,
    val chapter: String = "General NCERT",
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val selectedOption: String = "",
    val correctOption: String = "A",
    val explanation: String = "",
    val ncertRef: String = "",
    val reason: MistakeReason = MistakeReason.CONCEPT_GAP,
    val marksLost: Int = 5, // +4 missed + (-1) penalty
    val retestStep: Int = 0, // 0 -> due 7d, 1 -> due 21d, 2 -> Mastered
    val nextRetestEpochMs: Long = System.currentTimeMillis(),
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    val isMastered: Boolean get() = retestStep >= 2
    val isDueForRetest: Boolean get() = !isMastered && nextRetestEpochMs <= System.currentTimeMillis()
}

data class FocusSessionLog(
    val id: String = UUID.randomUUID().toString(),
    val subject: NeetSubject = NeetSubject.BIOLOGY,
    val chapter: String = "NCERT Revision",
    val durationMinutes: Int = 50,
    val completedAtMs: Long = System.currentTimeMillis(),
)

data class DisciplineSettings(
    val morningReminderEnabled: Boolean = false,
    val morningHour: Int = 7,
    val morningMinute: Int = 0,
    val revisionReminderEnabled: Boolean = false,
    val revisionHour: Int = 19,
    val revisionMinute: Int = 30,
    val sundayMockReminderEnabled: Boolean = false,
)

data class NtaMockResult(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "NTA Mock Test",
    val totalQuestions: Int = 45,
    val answeredCount: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val skippedCount: Int = 0,
    val scoreMarks: Int = 0,
    val maxMarks: Int = 180,
    val bioTimeSec: Int = 0,
    val chemTimeSec: Int = 0,
    val phyTimeSec: Int = 0,
    val bioCorrect: Int = 0,
    val chemCorrect: Int = 0,
    val phyCorrect: Int = 0,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    val negativeMarksLost: Int get() = wrongCount
    val accuracyPercent: Int
        get() = if (answeredCount <= 0) 0 else ((correctCount * 100f) / answeredCount).roundToInt()
}

data class WeeklyReportSnapshot(
    val focusMinutes7d: Int,
    val focusMinutesToday: Int,
    val chaptersCompletedTotal: Int,
    val totalSyllabusChapters: Int,
    val mockCount7d: Int,
    val bestMockPercent: Int,
    val negativeMarksLostTotal: Int,
    val masteredMistakes: Int,
    val pendingMistakes: Int,
    val readinessBand: String,
    val readinessNote: String,
    val weakestSubject: String,
    val recommendedFocus: String,
)

fun defaultExamDateMs(targetYear: Int): Long {
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, targetYear)
        set(Calendar.MONTH, Calendar.MAY)
        set(Calendar.DAY_OF_MONTH, 4)
        set(Calendar.HOUR_OF_DAY, 14)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

class CoachingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _plannerConfig = MutableStateFlow(loadPlannerConfig())
    val plannerConfigFlow: StateFlow<PlannerConfig> = _plannerConfig.asStateFlow()

    private val _mistakes = MutableStateFlow(loadMistakes())
    val mistakesFlow: StateFlow<List<MistakeEntry>> = _mistakes.asStateFlow()

    private val _focusLogs = MutableStateFlow(loadFocusLogs())
    val focusLogsFlow: StateFlow<List<FocusSessionLog>> = _focusLogs.asStateFlow()

    private val _discipline = MutableStateFlow(loadDiscipline())
    val disciplineFlow: StateFlow<DisciplineSettings> = _discipline.asStateFlow()

    private val _ntaMocks = MutableStateFlow(loadNtaMocks())
    val ntaMocksFlow: StateFlow<List<NtaMockResult>> = _ntaMocks.asStateFlow()

    fun updatePlannerConfig(config: PlannerConfig) {
        val cleaned = config.copy(
            dailyTargetHours = config.dailyTargetHours.coerceIn(2, 14),
            missedDaysCount = config.missedDaysCount.coerceIn(0, 60),
        )
        _plannerConfig.value = cleaned
        savePlannerConfig(cleaned)
    }

    fun toggleChapterComplete(chapterId: String) {
        val cur = _plannerConfig.value
        val nextSet = cur.completedChapterIds.toMutableSet()
        if (!nextSet.add(chapterId)) nextSet.remove(chapterId)
        updatePlannerConfig(cur.copy(completedChapterIds = nextSet))
    }

    fun autoRebalanceBacklog() {
        val cur = _plannerConfig.value
        val remainingDays = daysUntilExam(cur.examDateEpochMs)
        val remainingChapters = max(0, allChaptersFlat().size - cur.completedChapterIds.size)
        val suggestedHours = if (remainingDays > 0 && remainingChapters > 0) {
            val pacePerDay = remainingChapters.toFloat() / remainingDays.toFloat()
            when {
                pacePerDay >= 0.8f -> 11
                pacePerDay >= 0.55f -> 9
                pacePerDay >= 0.35f -> 7
                else -> 6
            }
        } else cur.dailyTargetHours
        updatePlannerConfig(
            cur.copy(
                missedDaysCount = 0,
                dailyTargetHours = max(cur.track.recommendedHours, suggestedHours).coerceIn(4, 12),
                lastRebalancedMs = System.currentTimeMillis(),
            )
        )
    }

    fun buildTodaySlots(dueReviewCount: Int): List<PlannerSlot> {
        val cfg = _plannerConfig.value
        val pending = allChaptersFlat().filterNot { cfg.completedChapterIds.contains(it.id) }
        val pool = pending.ifEmpty { allChaptersFlat() }
        val bio = pool.firstOrNull { it.subject == NeetSubject.BIOLOGY } ?: pool.first()
        val chem = pool.firstOrNull { it.subject == NeetSubject.CHEMISTRY } ?: pool.first()
        val phy = pool.firstOrNull { it.subject == NeetSubject.PHYSICS } ?: pool.first()

        val morningHrs = (cfg.dailyTargetHours * 0.30f).roundToInt().coerceAtLeast(1)
        val aftHrs = (cfg.dailyTargetHours * 0.30f).roundToInt().coerceAtLeast(1)
        val eveHrs = (cfg.dailyTargetHours * 0.25f).roundToInt().coerceAtLeast(1)

        return listOf(
            PlannerSlot(
                slotTitle = "Morning Concept Block (${morningHrs}h)",
                timeRange = "06:30 – ${6 + morningHrs}:30",
                chapterTitle = bio.title,
                chapterId = bio.id,
                subject = NeetSubject.BIOLOGY,
                taskFocus = "NCERT Line-by-Line + Audio Recap + Statement Traps",
                isCompleted = cfg.completedChapterIds.contains(bio.id),
            ),
            PlannerSlot(
                slotTitle = "Afternoon Numericals Block (${aftHrs}h)",
                timeRange = "13:30 – ${13 + aftHrs}:30",
                chapterTitle = phy.title,
                chapterId = phy.id,
                subject = NeetSubject.PHYSICS,
                taskFocus = "Formula Vault + 25 PYQ Numericals + Error Tagging",
                isCompleted = cfg.completedChapterIds.contains(phy.id),
            ),
            PlannerSlot(
                slotTitle = "Evening Reaction & NCERT (${eveHrs}h)",
                timeRange = "17:30 – ${17 + eveHrs}:30",
                chapterTitle = chem.title,
                chapterId = chem.id,
                subject = NeetSubject.CHEMISTRY,
                taskFocus = "Named Reactions + Exception Drill + 1-Page Sheet",
                isCompleted = cfg.completedChapterIds.contains(chem.id),
            ),
            PlannerSlot(
                slotTitle = "Night Active Recall (45 min)",
                timeRange = "21:30 – 22:15",
                chapterTitle = if (dueReviewCount > 0) "$dueReviewCount Due Spaced Cards" else "Mistake Diary Retest",
                chapterId = "__night_recall__",
                subject = NeetSubject.GENERAL,
                taskFocus = "Zero-guesswork check • Re-test wrong & flagged questions",
                isCompleted = false,
            ),
        )
    }

    fun addMistake(entry: MistakeEntry) {
        val cleanQ = entry.questionText.trim().take(600)
        if (cleanQ.isBlank()) return
        val current = _mistakes.value
        if (current.any { it.questionText.equals(cleanQ, ignoreCase = true) }) return
        val next = (listOf(entry.copy(questionText = cleanQ)) + current).take(250)
        _mistakes.value = next
        saveMistakes(next)
    }

    fun syncWrongDrillsIntoMistakes(attempts: List<DrillAttempt>) {
        val existing = _mistakes.value
        val existingKeys = existing.map { it.questionText.trim().lowercase() }.toMutableSet()
        val toAdd = mutableListOf<MistakeEntry>()
        for (att in attempts) {
            if (att.correct) continue
            val key = att.questionText.trim().lowercase()
            if (key.isBlank() || !existingKeys.add(key)) continue
            val reason = when (att.errorCategory) {
                ErrorCategory.SILLY_MISTAKE.name -> MistakeReason.SILLY_CALC
                ErrorCategory.FORMULA_FORGOT.name -> MistakeReason.MEMORY_LAPSE
                ErrorCategory.TIME_PRESSURE.name -> MistakeReason.GUESSWORK
                ErrorCategory.CONCEPT_GAP.name -> MistakeReason.CONCEPT_GAP
                else -> MistakeReason.CONCEPT_GAP
            }
            toAdd += MistakeEntry(
                subject = NeetSubject.fromRaw(att.subject),
                chapter = att.chapter,
                questionText = att.questionText.take(600),
                selectedOption = att.selectedOption,
                correctOption = att.correctOption,
                explanation = att.trapNote.ifBlank { att.shortcut },
                ncertRef = "${att.chapter} (NCERT)",
                reason = reason,
                marksLost = 5,
                retestStep = 0,
                nextRetestEpochMs = System.currentTimeMillis(), // Due immediately so student sees it
                createdAtMs = (att.createdAt?.seconds ?: (System.currentTimeMillis() / 1000)) * 1000L,
            )
        }
        if (toAdd.isNotEmpty()) {
            val next = (toAdd + existing).take(250)
            _mistakes.value = next
            saveMistakes(next)
        }
    }

    fun updateMistakeReason(id: String, reason: MistakeReason) {
        val next = _mistakes.value.map { if (it.id == id) it.copy(reason = reason) else it }
        _mistakes.value = next
        saveMistakes(next)
    }

    fun recordMistakeRetest(id: String, passed: Boolean) {
        val now = System.currentTimeMillis()
        val next = _mistakes.value.map { item ->
            if (item.id != id) item else {
                if (passed) {
                    val step = (item.retestStep + 1).coerceAtMost(2)
                    val delayDays = if (step == 1) 7L else 21L
                    item.copy(
                        retestStep = step,
                        nextRetestEpochMs = now + delayDays * 86_400_000L,
                    )
                } else {
                    item.copy(
                        retestStep = 0,
                        nextRetestEpochMs = now + 86_400_000L,
                    )
                }
            }
        }
        _mistakes.value = next
        saveMistakes(next)
    }

    fun deleteMistake(id: String) {
        val next = _mistakes.value.filterNot { it.id == id }
        _mistakes.value = next
        saveMistakes(next)
    }

    fun logFocusSession(subject: NeetSubject, chapter: String, minutes: Int) {
        if (minutes <= 0) return
        val entry = FocusSessionLog(
            subject = subject,
            chapter = chapter.trim().ifBlank { "Focused Study" },
            durationMinutes = minutes.coerceIn(1, 240),
            completedAtMs = System.currentTimeMillis(),
        )
        val next = (listOf(entry) + _focusLogs.value).take(200)
        _focusLogs.value = next
        saveFocusLogs(next)
    }

    fun updateDisciplineSettings(settings: DisciplineSettings) {
        _discipline.value = settings
        saveDiscipline(settings)
    }

    fun recordNtaMockResult(result: NtaMockResult) {
        val next = (listOf(result) + _ntaMocks.value).take(40)
        _ntaMocks.value = next
        saveNtaMocks(next)
    }

    fun buildWeeklyReport(): WeeklyReportSnapshot {
        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 86_400_000L
        val todayKey = dateKey(now)
        val logs = _focusLogs.value
        val focus7d = logs.filter { it.completedAtMs >= weekAgo }.sumOf { it.durationMinutes }
        val focusToday = logs.filter { dateKey(it.completedAtMs) == todayKey }.sumOf { it.durationMinutes }

        val mocks7d = _ntaMocks.value.filter { it.timestampMs >= weekAgo }
        val allMocks = _ntaMocks.value
        val bestPct = allMocks.maxOfOrNull {
            if (it.maxMarks > 0) ((it.scoreMarks.coerceAtLeast(0) * 100f) / it.maxMarks).roundToInt() else 0
        } ?: 0

        val allMistakes = _mistakes.value
        val negLost = allMistakes.sumOf { it.marksLost } + allMocks.sumOf { it.negativeMarksLost }
        val mastered = allMistakes.count { it.isMastered }
        val pending = allMistakes.count { !it.isMastered }

        val subjCounts = allMistakes.filter { !it.isMastered }.groupingBy { it.subject.shortLabel }.eachCount()
        val weakestSubj = subjCounts.maxByOrNull { it.value }?.key ?: "Balanced"

        val (band, note) = when {
            allMocks.isEmpty() -> "No Mock Data Yet" to "Attempt 1 NTA Mock Simulator test to unlock your honest score-band trend."
            bestPct >= 88 -> "Strong 630–680+ Zone" to "Excellent consistency! Protect accuracy by cutting negative marking below 5."
            bestPct >= 75 -> "Contender 540–620 Zone" to "Good base. Revise Mistake Diary daily to push into Government-seat territory."
            bestPct >= 55 -> "Building 400–530 Zone" to "Focus on NCERT Biology high-yield chapters + daily 50-min Numericals block."
            else -> "Foundation Stage (<400)" to "Follow Master Planner daily blocks & master 1 chapter per day with Trap Drills."
        }

        val totalChapters = allChaptersFlat().size
        return WeeklyReportSnapshot(
            focusMinutes7d = focus7d,
            focusMinutesToday = focusToday,
            chaptersCompletedTotal = _plannerConfig.value.completedChapterIds.size,
            totalSyllabusChapters = totalChapters,
            mockCount7d = mocks7d.size,
            bestMockPercent = bestPct,
            negativeMarksLostTotal = negLost,
            masteredMistakes = mastered,
            pendingMistakes = pending,
            readinessBand = band,
            readinessNote = note,
            weakestSubject = weakestSubj,
            recommendedFocus = if (pending > 0) "Clear $pending Mistake Diary item(s) + 1 $weakestSubj Trap Drill today."
            else "Complete today's Master Planner slots & take Sunday's full mock.",
        )
    }

    fun formatWeeklyReportShareText(studentName: String): String {
        val r = buildWeeklyReport()
        val hrs = r.focusMinutes7d / 60
        val mins = r.focusMinutes7d % 60
        return buildString {
            appendLine("Prof. NEET — Weekly Study Report Card")
            appendLine("Student: ${studentName.ifBlank { "NEET Aspirant" }}")
            appendLine("Date: ${SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())}")
            appendLine("────────────────────────")
            appendLine("• Focus Time (7d): ${hrs}h ${mins}m")
            appendLine("• Syllabus Progress: ${r.chaptersCompletedTotal}/${r.totalSyllabusChapters} chapters")
            appendLine("• Mocks Attempted (7d): ${r.mockCount7d} (Best: ${r.bestMockPercent}%)")
            appendLine("• Readiness Band: ${r.readinessBand}")
            appendLine("• Mistakes Mastered: ${r.masteredMistakes} | Pending: ${r.pendingMistakes}")
            appendLine("• Weakest Area: ${r.weakestSubject}")
            appendLine("• Next Step: ${r.recommendedFocus}")
        }
    }

    fun allChaptersFlat(): List<SyllabusChapter> = NeetSyllabus.chapters

    fun daysUntilExam(examEpochMs: Long): Int {
        val diff = examEpochMs - System.currentTimeMillis()
        return max(0, (diff / 86_400_000L).toInt())
    }

    // --- JSON Persistence ---
    private fun loadPlannerConfig(): PlannerConfig {
        val raw = prefs.getString(KEY_PLANNER, null) ?: return PlannerConfig()
        return runCatching {
            val o = JSONObject(raw)
            val track = StudentTrack.entries.firstOrNull { it.name == o.optString("track") } ?: StudentTrack.DROPPER
            val arr = o.optJSONArray("completedIds") ?: JSONArray()
            val ids = buildSet { for (i in 0 until arr.length()) add(arr.optString(i)) }
            PlannerConfig(
                track = track,
                examDateEpochMs = o.optLong("examDateEpochMs", defaultExamDateMs(2027)),
                dailyTargetHours = o.optInt("dailyTargetHours", track.recommendedHours),
                missedDaysCount = o.optInt("missedDaysCount", 0),
                completedChapterIds = ids,
                lastRebalancedMs = o.optLong("lastRebalancedMs", 0L),
            )
        }.getOrElse { PlannerConfig() }
    }

    private fun savePlannerConfig(c: PlannerConfig) {
        val o = JSONObject().apply {
            put("track", c.track.name)
            put("examDateEpochMs", c.examDateEpochMs)
            put("dailyTargetHours", c.dailyTargetHours)
            put("missedDaysCount", c.missedDaysCount)
            put("completedIds", JSONArray(c.completedChapterIds.toList()))
            put("lastRebalancedMs", c.lastRebalancedMs)
        }
        prefs.edit { putString(KEY_PLANNER, o.toString()) }
    }

    private fun loadMistakes(): List<MistakeEntry> {
        val raw = prefs.getString(KEY_MISTAKES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val optArr = o.optJSONArray("options") ?: JSONArray()
                val opts = buildList { for (j in 0 until optArr.length()) add(optArr.optString(j)) }
                val reason = MistakeReason.entries.firstOrNull { it.name == o.optString("reason") } ?: MistakeReason.CONCEPT_GAP
                MistakeEntry(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    subject = NeetSubject.fromRaw(o.optString("subject", NeetSubject.BIOLOGY.name)),
                    chapter = o.optString("chapter", "NCERT"),
                    questionText = o.optString("questionText"),
                    options = opts,
                    selectedOption = o.optString("selectedOption"),
                    correctOption = o.optString("correctOption", "A"),
                    explanation = o.optString("explanation"),
                    ncertRef = o.optString("ncertRef"),
                    reason = reason,
                    marksLost = o.optInt("marksLost", 5),
                    retestStep = o.optInt("retestStep", 0),
                    nextRetestEpochMs = o.optLong("nextRetestEpochMs", System.currentTimeMillis()),
                    createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveMistakes(list: List<MistakeEntry>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("subject", m.subject.name)
                    put("chapter", m.chapter)
                    put("questionText", m.questionText)
                    put("options", JSONArray(m.options))
                    put("selectedOption", m.selectedOption)
                    put("correctOption", m.correctOption)
                    put("explanation", m.explanation)
                    put("ncertRef", m.ncertRef)
                    put("reason", m.reason.name)
                    put("marksLost", m.marksLost)
                    put("retestStep", m.retestStep)
                    put("nextRetestEpochMs", m.nextRetestEpochMs)
                    put("createdAtMs", m.createdAtMs)
                }
            )
        }
        prefs.edit { putString(KEY_MISTAKES, arr.toString()) }
    }

    private fun loadFocusLogs(): List<FocusSessionLog> {
        val raw = prefs.getString(KEY_FOCUS_LOGS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                FocusSessionLog(
                    id = o.optString("id"),
                    subject = NeetSubject.fromRaw(o.optString("subject", NeetSubject.BIOLOGY.name)),
                    chapter = o.optString("chapter"),
                    durationMinutes = o.optInt("durationMinutes", 50),
                    completedAtMs = o.optLong("completedAtMs", 0L),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveFocusLogs(list: List<FocusSessionLog>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("subject", f.subject.name)
                    put("chapter", f.chapter)
                    put("durationMinutes", f.durationMinutes)
                    put("completedAtMs", f.completedAtMs)
                }
            )
        }
        prefs.edit { putString(KEY_FOCUS_LOGS, arr.toString()) }
    }

    private fun loadDiscipline(): DisciplineSettings {
        val raw = prefs.getString(KEY_DISCIPLINE, null) ?: return DisciplineSettings()
        return runCatching {
            val o = JSONObject(raw)
            DisciplineSettings(
                morningReminderEnabled = o.optBoolean("morningReminderEnabled", false),
                morningHour = o.optInt("morningHour", 7),
                morningMinute = o.optInt("morningMinute", 0),
                revisionReminderEnabled = o.optBoolean("revisionReminderEnabled", false),
                revisionHour = o.optInt("revisionHour", 19),
                revisionMinute = o.optInt("revisionMinute", 30),
                sundayMockReminderEnabled = o.optBoolean("sundayMockReminderEnabled", false),
            )
        }.getOrElse { DisciplineSettings() }
    }

    private fun saveDiscipline(d: DisciplineSettings) {
        val o = JSONObject().apply {
            put("morningReminderEnabled", d.morningReminderEnabled)
            put("morningHour", d.morningHour)
            put("morningMinute", d.morningMinute)
            put("revisionReminderEnabled", d.revisionReminderEnabled)
            put("revisionHour", d.revisionHour)
            put("revisionMinute", d.revisionMinute)
            put("sundayMockReminderEnabled", d.sundayMockReminderEnabled)
        }
        prefs.edit { putString(KEY_DISCIPLINE, o.toString()) }
    }

    private fun loadNtaMocks(): List<NtaMockResult> {
        val raw = prefs.getString(KEY_NTA_MOCKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                NtaMockResult(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    totalQuestions = o.optInt("totalQuestions", 45),
                    answeredCount = o.optInt("answeredCount", 0),
                    correctCount = o.optInt("correctCount", 0),
                    wrongCount = o.optInt("wrongCount", 0),
                    skippedCount = o.optInt("skippedCount", 0),
                    scoreMarks = o.optInt("scoreMarks", 0),
                    maxMarks = o.optInt("maxMarks", 180),
                    bioTimeSec = o.optInt("bioTimeSec", 0),
                    chemTimeSec = o.optInt("chemTimeSec", 0),
                    phyTimeSec = o.optInt("phyTimeSec", 0),
                    bioCorrect = o.optInt("bioCorrect", 0),
                    chemCorrect = o.optInt("chemCorrect", 0),
                    phyCorrect = o.optInt("phyCorrect", 0),
                    timestampMs = o.optLong("timestampMs", 0L),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveNtaMocks(list: List<NtaMockResult>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("totalQuestions", r.totalQuestions)
                    put("answeredCount", r.answeredCount)
                    put("correctCount", r.correctCount)
                    put("wrongCount", r.wrongCount)
                    put("skippedCount", r.skippedCount)
                    put("scoreMarks", r.scoreMarks)
                    put("maxMarks", r.maxMarks)
                    put("bioTimeSec", r.bioTimeSec)
                    put("chemTimeSec", r.chemTimeSec)
                    put("phyTimeSec", r.phyTimeSec)
                    put("bioCorrect", r.bioCorrect)
                    put("chemCorrect", r.chemCorrect)
                    put("phyCorrect", r.phyCorrect)
                    put("timestampMs", r.timestampMs)
                }
            )
        }
        prefs.edit { putString(KEY_NTA_MOCKS, arr.toString()) }
    }

    private fun dateKey(epochMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))

    companion object {
        private const val PREFS_NAME = "prof_neet_coaching_store"
        private const val KEY_PLANNER = "planner_config_json"
        private const val KEY_MISTAKES = "mistake_diary_json"
        private const val KEY_FOCUS_LOGS = "focus_logs_json"
        private const val KEY_DISCIPLINE = "discipline_settings_json"
        private const val KEY_NTA_MOCKS = "nta_mocks_json"
    }
}
