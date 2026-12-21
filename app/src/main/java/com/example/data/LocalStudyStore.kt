package com.example.data

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Local on-device store backed by SharedPreferences + JSON so the app runs
 * immediately without any login gate during testing. Mirrors the same models
 * used by ProfNeetRepository so Google Sign-In + Firestore sync can be
 * re-attached later without changing UI screens.
 */
class LocalStudyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(loadProfile())
    val profileFlow: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _sessions = MutableStateFlow(loadSessions())
    val sessionsFlow: StateFlow<List<StudySession>> = _sessions.asStateFlow()

    private val _messagesBySession = MutableStateFlow(loadAllMessages())

    private val _bookmarks = MutableStateFlow(loadBookmarks())
    val bookmarksFlow: StateFlow<List<RevisionBookmark>> = _bookmarks.asStateFlow()

    private val _drillAttempts = MutableStateFlow(loadDrillAttempts())
    val drillAttemptsFlow: StateFlow<List<DrillAttempt>> = _drillAttempts.asStateFlow()

    private val _chapterPdfs = MutableStateFlow(loadChapterPdfs())
    val chapterPdfsFlow: StateFlow<Map<String, String>> = _chapterPdfs.asStateFlow()

    private val _professorSettings = MutableStateFlow(loadProfessorSettings())
    val professorSettingsFlow: StateFlow<ProfessorVoiceSettings> = _professorSettings.asStateFlow()

    private val _spacedReviews = MutableStateFlow(loadSpacedReviews())
    val spacedReviewFlow: StateFlow<List<SpacedReviewItem>> = _spacedReviews.asStateFlow()

    private val _dailyMission = MutableStateFlow(loadDailyMission())
    val dailyMissionFlow: StateFlow<DailyMissionState> = _dailyMission.asStateFlow()

    private val _mockHistory = MutableStateFlow(loadMockHistory())
    val mockHistoryFlow: StateFlow<List<MockHistorySummary>> = _mockHistory.asStateFlow()

    fun updateProfessorSettings(settings: ProfessorVoiceSettings) {
        val cleaned = settings.copy(
            customInstruction = settings.customInstruction.trim().take(600),
        )
        _professorSettings.value = cleaned
        saveProfessorSettings(cleaned)
    }

    fun attachPdfToChapter(chapterId: String, uriString: String) {
        val next = _chapterPdfs.value.toMutableMap()
        next[chapterId] = uriString
        _chapterPdfs.value = next
        saveChapterPdfs(next)
    }

    fun removeChapterPdf(chapterId: String) {
        val next = _chapterPdfs.value.toMutableMap()
        next.remove(chapterId)
        _chapterPdfs.value = next
        saveChapterPdfs(next)
        prefs.edit { remove("page_$chapterId") }
    }

    fun getLastPage(chapterId: String): Int =
        prefs.getInt("page_$chapterId", 0).coerceAtLeast(0)

    fun saveLastPage(chapterId: String, pageIndex: Int) {
        prefs.edit { putInt("page_$chapterId", pageIndex.coerceAtLeast(0)) }
    }

    fun observeMessages(sessionId: String): Flow<List<SessionMessage>> =
        _messagesBySession.map { map -> map[sessionId].orEmpty() }

    fun updateLanguage(language: TeachingLanguage) {
        val updated = _profile.value.copy(
            preferredLanguage = language.name,
            updatedAt = Timestamp.now(),
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun updateTargetYear(year: Long) {
        val updated = _profile.value.copy(
            targetYear = year.coerceIn(2025L, 2035L),
            updatedAt = Timestamp.now(),
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun updateDisplayName(name: String) {
        val clean = name.trim().take(80).ifBlank { "NEET Aspirant" }
        val updated = _profile.value.copy(
            displayName = clean,
            updatedAt = Timestamp.now(),
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun createSession(
        title: String,
        subject: NeetSubject,
        chapter: String,
        language: TeachingLanguage,
        preview: String,
    ): String {
        val id = UUID.randomUUID().toString()
        val now = Timestamp.now()
        val session = StudySession(
            id = id,
            userId = GUEST_UID,
            title = title.trim().take(120).ifBlank { "Prof. NEET Session" },
            subject = subject.name,
            chapter = chapter.trim().take(120),
            language = language.name,
            messageCount = 0L,
            lastPreview = preview.trim().take(240),
            createdAt = now,
            updatedAt = now,
        )
        val next = listOf(session) + _sessions.value
        _sessions.value = next
        saveSessions(next)
        return id
    }

    fun appendMessage(
        sessionId: String,
        role: String,
        text: String,
        hasImage: Boolean,
        updatedTitle: String? = null,
    ) {
        val now = Timestamp.now()
        val safeRole = if (role == "MODEL") "MODEL" else "USER"
        val safeText = text.trim().take(20000).ifBlank { "(empty)" }
        val newMsg = SessionMessage(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            role = safeRole,
            text = safeText,
            hasImage = hasImage,
            createdAt = now,
        )

        val currentMap = _messagesBySession.value.toMutableMap()
        val updatedList = currentMap[sessionId].orEmpty() + newMsg
        currentMap[sessionId] = updatedList
        _messagesBySession.value = currentMap
        saveAllMessages(currentMap)

        val updatedSessions = _sessions.value.map { session ->
            if (session.id == sessionId) {
                session.copy(
                    title = if (!updatedTitle.isNullOrBlank()) updatedTitle.trim().take(120) else session.title,
                    messageCount = updatedList.size.toLong(),
                    lastPreview = safeText.replace("\n", " ").take(240),
                    updatedAt = now,
                )
            } else session
        }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
        _sessions.value = updatedSessions
        saveSessions(updatedSessions)
    }

    fun deleteSession(sessionId: String) {
        val nextSessions = _sessions.value.filterNot { it.id == sessionId }
        _sessions.value = nextSessions
        saveSessions(nextSessions)

        val nextMap = _messagesBySession.value.toMutableMap()
        nextMap.remove(sessionId)
        _messagesBySession.value = nextMap
        saveAllMessages(nextMap)
    }

    fun saveBookmark(
        title: String,
        subject: NeetSubject,
        chapter: String,
        kind: BookmarkKind,
        content: String,
        ncertRef: String? = null,
        trick: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val now = Timestamp.now()
        val item = RevisionBookmark(
            id = id,
            userId = GUEST_UID,
            title = title.trim().take(140).ifBlank { "Saved Note" },
            subject = subject.name,
            chapter = chapter.trim().take(120),
            kind = kind.name,
            content = content.trim().take(16000).ifBlank { "—" },
            ncertRef = ncertRef?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
            trick = trick?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
            mastered = false,
            createdAt = now,
            updatedAt = now,
        )
        val next = listOf(item) + _bookmarks.value
        _bookmarks.value = next
        saveBookmarks(next)
        // Auto-queue saved traps/tricks/concepts into the 1-3-7-21 day Spaced Repetition deck
        addSpacedReviewItem(
            title = item.title,
            subject = subject,
            chapter = item.chapter,
            prompt = "Recall key ${kind.label} from ${item.chapter.ifBlank { "NCERT" }}: ${item.title}",
            answer = item.content.take(700),
            trick = item.trick.orEmpty(),
            dueInDays = 1,
        )
        return id
    }

    fun toggleBookmarkMastered(bookmarkId: String, mastered: Boolean) {
        val now = Timestamp.now()
        val next = _bookmarks.value.map {
            if (it.id == bookmarkId) it.copy(mastered = mastered, updatedAt = now) else it
        }
        _bookmarks.value = next
        saveBookmarks(next)
    }

    fun deleteBookmark(bookmarkId: String) {
        val next = _bookmarks.value.filterNot { it.id == bookmarkId }
        _bookmarks.value = next
        saveBookmarks(next)
    }

    fun recordDrillAttempt(
        question: GeneratedDrillQuestion,
        selectedOption: String,
        correct: Boolean,
    ) {
        val now = Timestamp.now()
        val coreSubject = if (question.subject == NeetSubject.GENERAL) NeetSubject.BIOLOGY else question.subject
        val attempt = DrillAttempt(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            subject = coreSubject.name,
            chapter = question.chapter.trim().take(120).ifBlank { "General" },
            questionType = question.questionType.name,
            questionText = question.questionText.trim().take(2000).ifBlank { "Question" },
            selectedOption = selectedOption.trim().take(40).ifBlank { "A" },
            correctOption = question.correctOption.trim().take(40).ifBlank { "A" },
            correct = correct,
            trapNote = question.trapNote.trim().take(1000),
            shortcut = question.shortcut.trim().take(1000),
            errorCategory = if (correct) null else ErrorCategory.CONCEPT_GAP.name,
            createdAt = now,
        )
        val nextAttempts = (listOf(attempt) + _drillAttempts.value).take(100)
        _drillAttempts.value = nextAttempts
        saveDrillAttempts(nextAttempts)

        if (!correct) {
            addSpacedReviewItem(
                title = "${coreSubject.shortLabel}: ${attempt.chapter}",
                subject = coreSubject,
                chapter = attempt.chapter,
                prompt = attempt.questionText.take(400),
                answer = "Correct: Option ${attempt.correctOption}. ${question.coreConcept.take(350)}",
                trick = question.shortcut,
                dueInDays = 1,
            )
        }
        markMissionStep(practiceMcqs = true)

        val prev = _profile.value
        val newSolved = prev.questionsSolved + 1L
        val newCorrect = if (correct) prev.correctAnswers + 1L else prev.correctAnswers
        val newStreak = if (correct) prev.currentStreak + 1L else 0L
        val updatedProfile = prev.copy(
            questionsSolved = newSolved,
            correctAnswers = newCorrect.coerceAtMost(newSolved),
            currentStreak = newStreak,
            updatedAt = now,
        )
        _profile.value = updatedProfile
        saveProfile(updatedProfile)
    }

    fun tagAttemptErrorCategory(attemptId: String, category: ErrorCategory) {
        val next = _drillAttempts.value.map { att ->
            if (att.id == attemptId) att.copy(errorCategory = category.name) else att
        }
        _drillAttempts.value = next
        saveDrillAttempts(next)
    }

    fun addSpacedReviewItem(
        title: String,
        subject: NeetSubject,
        chapter: String,
        prompt: String,
        answer: String,
        trick: String = "",
        dueInDays: Int = 1,
    ) {
        val cleanPrompt = prompt.trim().take(500)
        if (cleanPrompt.isBlank()) return
        // Avoid duplicates for the same prompt
        if (_spacedReviews.value.any { it.prompt.equals(cleanPrompt, ignoreCase = true) }) return
        val dueMs = System.currentTimeMillis() + (dueInDays.coerceAtLeast(0) * 86_400_000L)
        val item = SpacedReviewItem(
            id = UUID.randomUUID().toString(),
            title = title.trim().take(120).ifBlank { "NCERT Recall" },
            subject = subject,
            chapter = chapter.trim().take(100),
            prompt = cleanPrompt,
            answer = answer.trim().take(1200),
            trick = trick.trim().take(400),
            intervalStep = 0,
            nextDueEpochMs = dueMs,
            reviewCount = 0,
        )
        val next = (listOf(item) + _spacedReviews.value).take(200)
        _spacedReviews.value = next
        saveSpacedReviews(next)
    }

    /**
     * Advances an item along the scientific 1 -> 3 -> 7 -> 21 day curve.
     * quality: 0 = Again (reset to 1d), 1 = Good (next interval), 2 = Easy (skip +2 steps)
     */
    fun gradeSpacedReview(itemId: String, quality: Int) {
        val nowMs = System.currentTimeMillis()
        val next = _spacedReviews.value.map { item ->
            if (item.id != itemId) item else {
                val nextStep = when (quality) {
                    0 -> 0
                    2 -> (item.intervalStep + 2).coerceAtMost(4)
                    else -> (item.intervalStep + 1).coerceAtMost(4)
                }
                val days = if (nextStep >= 4) 30 else SpacedReviewItem.SPACED_INTERVALS[nextStep]
                item.copy(
                    intervalStep = nextStep,
                    nextDueEpochMs = nowMs + days * 86_400_000L,
                    reviewCount = item.reviewCount + 1,
                )
            }
        }
        _spacedReviews.value = next
        saveSpacedReviews(next)
        markMissionStep(spacedReview = true)
    }

    fun deleteSpacedReviewItem(itemId: String) {
        val next = _spacedReviews.value.filterNot { it.id == itemId }
        _spacedReviews.value = next
        saveSpacedReviews(next)
    }

    fun markMissionStep(
        readPdf: Boolean? = null,
        practiceMcqs: Boolean? = null,
        spacedReview: Boolean? = null,
        flowchartOrTrick: Boolean? = null,
    ) {
        val today = todayDateKey()
        val current = ensureTodayMission(_dailyMission.value, today)
        val updatedBase = current.copy(
            readPdfDone = readPdf ?: current.readPdfDone,
            practiceMcqsDone = practiceMcqs ?: current.practiceMcqsDone,
            spacedReviewDone = spacedReview ?: current.spacedReviewDone,
            flowchartOrTrickDone = flowchartOrTrick ?: current.flowchartOrTrickDone,
        )
        val finalState = if (updatedBase.completedCount >= 3 && updatedBase.lastCompletedDateKey != today) {
            updatedBase.copy(
                dailyStreakDays = updatedBase.dailyStreakDays + 1,
                lastCompletedDateKey = today,
            )
        } else {
            updatedBase
        }
        _dailyMission.value = finalState
        saveDailyMission(finalState)
    }

    fun recordMockHistory(session: MockTestSession) {
        val entry = MockHistorySummary(
            id = session.id,
            title = session.title,
            scoreMarks = session.scoreMarks,
            maxMarks = session.maxMarks,
            correctCount = session.correctCount,
            wrongCount = session.wrongCount,
            skippedCount = session.skippedCount,
            timestampMs = System.currentTimeMillis(),
        )
        val next = (listOf(entry) + _mockHistory.value).take(30)
        _mockHistory.value = next
        saveMockHistory(next)
        markMissionStep(practiceMcqs = true)
    }

    fun clearAllLocalData() {
        prefs.edit { clear() }
        val freshProfile = defaultProfile()
        _profile.value = freshProfile
        _sessions.value = emptyList()
        _messagesBySession.value = emptyMap()
        _bookmarks.value = emptyList()
        _drillAttempts.value = emptyList()
        _chapterPdfs.value = emptyMap()
        _professorSettings.value = ProfessorVoiceSettings()
        _spacedReviews.value = emptyList()
        _dailyMission.value = DailyMissionState(dateKey = todayDateKey())
        _mockHistory.value = emptyList()
        saveProfile(freshProfile)
    }

    // --- Serialization helpers ---

    private fun defaultProfile(): UserProfile {
        val now = Timestamp.now()
        return UserProfile(
            id = GUEST_UID,
            userId = GUEST_UID,
            displayName = "Future Doctor",
            preferredLanguage = TeachingLanguage.ENGLISH.name,
            targetYear = 2027L,
            questionsSolved = 0L,
            correctAnswers = 0L,
            currentStreak = 0L,
            createdAt = now,
            updatedAt = now,
        )
    }

    private fun loadProfile(): UserProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return defaultProfile()
        return runCatching {
            val o = JSONObject(raw)
            UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = o.optString("displayName", "Future Doctor"),
                preferredLanguage = o.optString("preferredLanguage", TeachingLanguage.ENGLISH.name),
                targetYear = o.optLong("targetYear", 2027L),
                questionsSolved = o.optLong("questionsSolved", 0L),
                correctAnswers = o.optLong("correctAnswers", 0L),
                currentStreak = o.optLong("currentStreak", 0L),
                createdAt = Timestamp(o.optLong("createdAtSec", Timestamp.now().seconds), 0),
                updatedAt = Timestamp(o.optLong("updatedAtSec", Timestamp.now().seconds), 0),
            )
        }.getOrElse { defaultProfile() }
    }

    private fun saveProfile(p: UserProfile) {
        val o = JSONObject().apply {
            put("displayName", p.displayName)
            put("preferredLanguage", p.preferredLanguage)
            put("targetYear", p.targetYear)
            put("questionsSolved", p.questionsSolved)
            put("correctAnswers", p.correctAnswers)
            put("currentStreak", p.currentStreak)
            put("createdAtSec", p.createdAt?.seconds ?: 0L)
            put("updatedAtSec", p.updatedAt?.seconds ?: 0L)
        }
        prefs.edit { putString(KEY_PROFILE, o.toString()) }
    }

    private fun loadSessions(): List<StudySession> {
        val raw = prefs.getString(KEY_SESSIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StudySession(
                    id = o.optString("id"),
                    userId = GUEST_UID,
                    title = o.optString("title"),
                    subject = o.optString("subject", NeetSubject.GENERAL.name),
                    chapter = o.optString("chapter"),
                    language = o.optString("language", TeachingLanguage.ENGLISH.name),
                    messageCount = o.optLong("messageCount", 0L),
                    lastPreview = o.optString("lastPreview"),
                    createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                    updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveSessions(list: List<StudySession>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("subject", s.subject)
                    put("chapter", s.chapter)
                    put("language", s.language)
                    put("messageCount", s.messageCount)
                    put("lastPreview", s.lastPreview)
                    put("createdAtSec", s.createdAt?.seconds ?: 0L)
                    put("updatedAtSec", s.updatedAt?.seconds ?: 0L)
                }
            )
        }
        prefs.edit { putString(KEY_SESSIONS, arr.toString()) }
    }

    private fun loadAllMessages(): Map<String, List<SessionMessage>> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<SessionMessage>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val sid = keys.next()
                val arr = root.getJSONArray(sid)
                result[sid] = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    SessionMessage(
                        id = o.optString("id"),
                        userId = GUEST_UID,
                        role = o.optString("role", "USER"),
                        text = o.optString("text"),
                        hasImage = o.optBoolean("hasImage", false),
                        createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                    )
                }
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun saveAllMessages(map: Map<String, List<SessionMessage>>) {
        val root = JSONObject()
        map.forEach { (sid, list) ->
            val arr = JSONArray()
            list.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("role", m.role)
                        put("text", m.text)
                        put("hasImage", m.hasImage)
                        put("createdAtSec", m.createdAt?.seconds ?: 0L)
                    }
                )
            }
            root.put(sid, arr)
        }
        prefs.edit { putString(KEY_MESSAGES, root.toString()) }
    }

    private fun loadBookmarks(): List<RevisionBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RevisionBookmark(
                    id = o.optString("id"),
                    userId = GUEST_UID,
                    title = o.optString("title"),
                    subject = o.optString("subject", NeetSubject.GENERAL.name),
                    chapter = o.optString("chapter"),
                    kind = o.optString("kind", BookmarkKind.CONCEPT.name),
                    content = o.optString("content"),
                    ncertRef = o.optString("ncertRef").takeIf { it.isNotEmpty() },
                    trick = o.optString("trick").takeIf { it.isNotEmpty() },
                    mastered = o.optBoolean("mastered", false),
                    createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                    updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveBookmarks(list: List<RevisionBookmark>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("subject", b.subject)
                    put("chapter", b.chapter)
                    put("kind", b.kind)
                    put("content", b.content)
                    if (!b.ncertRef.isNullOrBlank()) put("ncertRef", b.ncertRef)
                    if (!b.trick.isNullOrBlank()) put("trick", b.trick)
                    put("mastered", b.mastered)
                    put("createdAtSec", b.createdAt?.seconds ?: 0L)
                    put("updatedAtSec", b.updatedAt?.seconds ?: 0L)
                }
            )
        }
        prefs.edit { putString(KEY_BOOKMARKS, arr.toString()) }
    }

    private fun loadDrillAttempts(): List<DrillAttempt> {
        val raw = prefs.getString(KEY_ATTEMPTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DrillAttempt(
                    id = o.optString("id"),
                    userId = GUEST_UID,
                    subject = o.optString("subject", NeetSubject.BIOLOGY.name),
                    chapter = o.optString("chapter"),
                    questionType = o.optString("questionType", DrillQuestionType.MCQ.name),
                    questionText = o.optString("questionText"),
                    selectedOption = o.optString("selectedOption"),
                    correctOption = o.optString("correctOption"),
                    correct = o.optBoolean("correct", false),
                    trapNote = o.optString("trapNote"),
                    shortcut = o.optString("shortcut"),
                    errorCategory = o.optString("errorCategory").takeIf { it.isNotBlank() },
                    createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveDrillAttempts(list: List<DrillAttempt>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("subject", a.subject)
                    put("chapter", a.chapter)
                    put("questionType", a.questionType)
                    put("questionText", a.questionText)
                    put("selectedOption", a.selectedOption)
                    put("correctOption", a.correctOption)
                    put("correct", a.correct)
                    put("trapNote", a.trapNote)
                    put("shortcut", a.shortcut)
                    if (!a.errorCategory.isNullOrBlank()) put("errorCategory", a.errorCategory)
                    put("createdAtSec", a.createdAt?.seconds ?: 0L)
                }
            )
        }
        prefs.edit { putString(KEY_ATTEMPTS, arr.toString()) }
    }

    private fun loadChapterPdfs(): Map<String, String> {
        val raw = prefs.getString(KEY_CHAPTER_PDFS, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optString(k)
                if (v.isNotBlank()) result[k] = v
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun saveChapterPdfs(map: Map<String, String>) {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        prefs.edit { putString(KEY_CHAPTER_PDFS, o.toString()) }
    }

    private fun loadProfessorSettings(): ProfessorVoiceSettings {
        val raw = prefs.getString(KEY_PROF_SETTINGS, null) ?: return ProfessorVoiceSettings()
        return runCatching {
            val o = JSONObject(raw)
            val depthName = o.optString("explanationDepth", ExplanationDepth.BALANCED.name)
            val depth = ExplanationDepth.entries.firstOrNull { it.name == depthName }
                ?: ExplanationDepth.BALANCED
            ProfessorVoiceSettings(
                readLineFirst = o.optBoolean("readLineFirst", true),
                avoidGreetings = o.optBoolean("avoidGreetings", true),
                explanationDepth = depth,
                customInstruction = o.optString("customInstruction", ""),
                lockLanguage = o.optBoolean("lockLanguage", true),
                voiceReadOnly = o.optBoolean("voiceReadOnly", false),
                autoSyncPdfPage = o.optBoolean("autoSyncPdfPage", true),
                autoAdvancePages = o.optBoolean("autoAdvancePages", true),
                pauseAfterEachLine = o.optBoolean("pauseAfterEachLine", false),
            )
        }.getOrElse { ProfessorVoiceSettings() }
    }

    private fun saveProfessorSettings(s: ProfessorVoiceSettings) {
        val o = JSONObject().apply {
            put("readLineFirst", s.readLineFirst)
            put("avoidGreetings", s.avoidGreetings)
            put("explanationDepth", s.explanationDepth.name)
            put("customInstruction", s.customInstruction)
            put("lockLanguage", s.lockLanguage)
            put("voiceReadOnly", s.voiceReadOnly)
            put("autoSyncPdfPage", s.autoSyncPdfPage)
            put("autoAdvancePages", s.autoAdvancePages)
            put("pauseAfterEachLine", s.pauseAfterEachLine)
        }
        prefs.edit { putString(KEY_PROF_SETTINGS, o.toString()) }
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - 86_400_000L))

    private fun ensureTodayMission(state: DailyMissionState, today: String): DailyMissionState {
        if (state.dateKey == today) return state
        val keepStreak = state.lastCompletedDateKey == today || state.lastCompletedDateKey == yesterdayDateKey()
        return DailyMissionState(
            dateKey = today,
            dailyStreakDays = if (keepStreak) state.dailyStreakDays else 0,
            lastCompletedDateKey = state.lastCompletedDateKey,
        )
    }

    private fun loadDailyMission(): DailyMissionState {
        val today = todayDateKey()
        val raw = prefs.getString(KEY_DAILY_MISSION, null) ?: return DailyMissionState(dateKey = today)
        val parsed = runCatching {
            val o = JSONObject(raw)
            DailyMissionState(
                dateKey = o.optString("dateKey", today),
                readPdfDone = o.optBoolean("readPdfDone", false),
                practiceMcqsDone = o.optBoolean("practiceMcqsDone", false),
                spacedReviewDone = o.optBoolean("spacedReviewDone", false),
                flowchartOrTrickDone = o.optBoolean("flowchartOrTrickDone", false),
                dailyStreakDays = o.optInt("dailyStreakDays", 0),
                lastCompletedDateKey = o.optString("lastCompletedDateKey", ""),
            )
        }.getOrElse { DailyMissionState(dateKey = today) }
        return ensureTodayMission(parsed, today)
    }

    private fun saveDailyMission(m: DailyMissionState) {
        val o = JSONObject().apply {
            put("dateKey", m.dateKey)
            put("readPdfDone", m.readPdfDone)
            put("practiceMcqsDone", m.practiceMcqsDone)
            put("spacedReviewDone", m.spacedReviewDone)
            put("flowchartOrTrickDone", m.flowchartOrTrickDone)
            put("dailyStreakDays", m.dailyStreakDays)
            put("lastCompletedDateKey", m.lastCompletedDateKey)
        }
        prefs.edit { putString(KEY_DAILY_MISSION, o.toString()) }
    }

    private fun loadSpacedReviews(): List<SpacedReviewItem> {
        val raw = prefs.getString(KEY_SPACED_REVIEWS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                SpacedReviewItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    subject = NeetSubject.fromRaw(o.optString("subject", NeetSubject.BIOLOGY.name)),
                    chapter = o.optString("chapter"),
                    prompt = o.optString("prompt"),
                    answer = o.optString("answer"),
                    trick = o.optString("trick"),
                    intervalStep = o.optInt("intervalStep", 0),
                    nextDueEpochMs = o.optLong("nextDueEpochMs", System.currentTimeMillis()),
                    reviewCount = o.optInt("reviewCount", 0),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveSpacedReviews(list: List<SpacedReviewItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("subject", item.subject.name)
                    put("chapter", item.chapter)
                    put("prompt", item.prompt)
                    put("answer", item.answer)
                    put("trick", item.trick)
                    put("intervalStep", item.intervalStep)
                    put("nextDueEpochMs", item.nextDueEpochMs)
                    put("reviewCount", item.reviewCount)
                }
            )
        }
        prefs.edit { putString(KEY_SPACED_REVIEWS, arr.toString()) }
    }

    private fun loadMockHistory(): List<MockHistorySummary> {
        val raw = prefs.getString(KEY_MOCK_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                MockHistorySummary(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    scoreMarks = o.optInt("scoreMarks", 0),
                    maxMarks = o.optInt("maxMarks", 0),
                    correctCount = o.optInt("correctCount", 0),
                    wrongCount = o.optInt("wrongCount", 0),
                    skippedCount = o.optInt("skippedCount", 0),
                    timestampMs = o.optLong("timestampMs", 0L),
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveMockHistory(list: List<MockHistorySummary>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("scoreMarks", m.scoreMarks)
                    put("maxMarks", m.maxMarks)
                    put("correctCount", m.correctCount)
                    put("wrongCount", m.wrongCount)
                    put("skippedCount", m.skippedCount)
                    put("timestampMs", m.timestampMs)
                }
            )
        }
        prefs.edit { putString(KEY_MOCK_HISTORY, arr.toString()) }
    }

    companion object {
        private const val PREFS_NAME = "prof_neet_local_store"
        private const val KEY_PROFILE = "profile_json"
        private const val KEY_SESSIONS = "sessions_json"
        private const val KEY_MESSAGES = "messages_json"
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_ATTEMPTS = "attempts_json"
        private const val KEY_CHAPTER_PDFS = "chapter_pdfs_json"
        private const val KEY_PROF_SETTINGS = "professor_voice_settings_json"
        private const val KEY_SPACED_REVIEWS = "spaced_reviews_json"
        private const val KEY_DAILY_MISSION = "daily_mission_json"
        private const val KEY_MOCK_HISTORY = "mock_history_json"
        const val GUEST_UID = "local_guest"
    }
}
