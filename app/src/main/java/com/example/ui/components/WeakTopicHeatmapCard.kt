package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DrillAttempt
import com.example.data.MockHistorySummary
import com.example.data.NeetSubject
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.PhysicsAccent
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TrapAmberBright
import java.util.Calendar
import java.util.concurrent.TimeUnit

private data class SubjectStat(
    val subject: NeetSubject,
    val attempted: Int,
    val correct: Int,
) {
    val accuracy: Int get() = if (attempted == 0) -1 else ((correct * 100) / attempted)
}

private data class WeakChapterStat(
    val chapter: String,
    val subject: NeetSubject,
    val attempted: Int,
    val wrongCount: Int,
) {
    val accuracy: Int get() = if (attempted == 0) 0 else (((attempted - wrongCount) * 100) / attempted)
}

private fun calculateDaysToNeet(targetYear: Long): Pair<Int, Int> {
    val now = Calendar.getInstance()
    fun firstSundayOfMay(year: Int): Calendar = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, Calendar.MAY)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 14)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val dayOfWeek = get(Calendar.DAY_OF_WEEK)
        val daysToAdd = (Calendar.SUNDAY - dayOfWeek + 7) % 7
        add(Calendar.DAY_OF_MONTH, daysToAdd)
    }

    var examYear = targetYear.toInt().coerceAtLeast(now.get(Calendar.YEAR))
    var examDate = firstSundayOfMay(examYear)
    if (examDate.timeInMillis <= now.timeInMillis) {
        examYear += 1
        examDate = firstSundayOfMay(examYear)
    }
    val diffMs = (examDate.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs).toInt().coerceAtLeast(1)
    return days to examYear
}

/**
 * Displays the live NEET-UG Smart Exam Countdown alongside a real data-driven
 * Weak-Topic Heatmap calculated from Drill attempts and Mock Test history.
 */
@Composable
fun WeakTopicHeatmapCard(
    targetYear: Long,
    drillAttempts: List<DrillAttempt>,
    mockHistory: List<MockHistorySummary>,
    isHindi: Boolean,
    onReviseWeakChapter: (String, NeetSubject) -> Unit,
    onOpenDrill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (daysLeft, examYear) = remember(targetYear) { calculateDaysToNeet(targetYear) }
    val weeksLeft = (daysLeft / 7).coerceAtLeast(1)

    val subjectStats = remember(drillAttempts, mockHistory) {
        NeetSubject.coreSubjects.map { subj ->
            val drills = drillAttempts.filter { it.subjectEnum == subj }
            val mocks = mockHistory.filter { it.title.contains(subj.label, ignoreCase = true) }
            val attempted = drills.size + mocks.sumOf { it.correctCount + it.wrongCount }
            val correct = drills.count { it.correct } + mocks.sumOf { it.correctCount }
            SubjectStat(subj, attempted, correct)
        }
    }

    val weakChapters = remember(drillAttempts) {
        drillAttempts
            .filter { it.chapter.isNotBlank() }
            .groupBy { it.chapter to it.subjectEnum }
            .map { (key, list) ->
                WeakChapterStat(
                    chapter = key.first,
                    subject = key.second,
                    attempted = list.size,
                    wrongCount = list.count { !it.correct },
                )
            }
            .filter { it.wrongCount > 0 }
            .sortedWith(compareBy<WeakChapterStat> { it.accuracy }.thenByDescending { it.wrongCount })
            .take(3)
    }

    val primaryWeakChapter = weakChapters.firstOrNull()

    val scoreProjection = remember(subjectStats, drillAttempts, mockHistory) {
        val totalAttempted = subjectStats.sumOf { it.attempted }
        val totalCorrect = subjectStats.sumOf { it.correct }
        if (totalAttempted < 5) {
            null
        } else {
            val overallAcc = totalCorrect.toDouble() / totalAttempted.toDouble()
            // NEET marking scheme (+4 / -1): net score fraction = (5*acc - 1)/4
            val subjectWeights = mapOf(
                NeetSubject.PHYSICS to 180.0,
                NeetSubject.CHEMISTRY to 180.0,
                NeetSubject.BIOLOGY to 360.0,
            )
            val weightedScore = subjectWeights.entries.sumOf { (subj, maxMarks) ->
                val stat = subjectStats.firstOrNull { it.subject == subj }
                val acc = if (stat != null && stat.attempted >= 3) {
                    stat.correct.toDouble() / stat.attempted.toDouble()
                } else {
                    overallAcc
                }
                val netRatio = ((5.0 * acc) - 1.0) / 4.0
                maxMarks * netRatio.coerceIn(0.0, 1.0)
            }
            val mid = weightedScore.toInt().coerceIn(0, 720)
            val margin = when {
                totalAttempted >= 100 -> 15
                totalAttempted >= 30 -> 25
                else -> 35
            }
            val low = (mid - margin).coerceAtLeast(0)
            val high = (mid + margin).coerceAtMost(720)
            val targetScore = 600
            val gapToTarget = (targetScore - mid).coerceAtLeast(0)
            val weakCount = weakChapters.size
            Triple(Triple(low, high, mid), Pair(totalAttempted, (overallAcc * 100).toInt()), Pair(gapToTarget, weakCount))
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weak_topic_heatmap_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Smart Exam Countdown Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NEET-UG $examYear COUNTDOWN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isHindi) "$weeksLeft हफ्ते बाकी • रोज़ 1 कमज़ोर टॉपिक पक्का करें"
                            else "$weeksLeft weeks left • Aim for 1 weak topic daily",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "$daysLeft",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Text(
                                text = "DAYS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            // Heatmap Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHindi) "कमज़ोर-विषय हीटमैप" else "Weak-Topic Heatmap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (drillAttempts.isEmpty() && mockHistory.isEmpty()) "No attempts yet" else "Live data",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Subject Accuracy Heatmap Bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                subjectStats.forEach { st ->
                    val subjAccent = when (st.subject) {
                        NeetSubject.PHYSICS -> PhysicsAccent
                        NeetSubject.CHEMISTRY -> ChemistryAccent
                        NeetSubject.BIOLOGY -> BiologyAccent
                        NeetSubject.GENERAL -> MaterialTheme.colorScheme.primary
                    }
                    val zoneColor: Color
                    val zoneLabel: String
                    when {
                        st.accuracy < 0 -> {
                            zoneColor = MaterialTheme.colorScheme.outlineVariant
                            zoneLabel = "Map"
                        }
                        st.accuracy < 50 -> {
                            zoneColor = MaterialTheme.colorScheme.error
                            zoneLabel = "Weak"
                        }
                        st.accuracy < 75 -> {
                            zoneColor = TrapAmberBright
                            zoneLabel = "Revise"
                        }
                        else -> {
                            zoneColor = SuccessEmerald
                            zoneLabel = "Strong"
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (st.accuracy < 0) MaterialTheme.colorScheme.surfaceContainerLow else zoneColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (st.accuracy < 0) MaterialTheme.colorScheme.outlineVariant else zoneColor.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = st.subject.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = subjAccent,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (st.accuracy < 0) "—" else "${st.accuracy}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            LinearProgressIndicator(
                                progress = { if (st.accuracy < 0) 0f else (st.accuracy / 100f).coerceIn(0f, 1f) },
                                color = zoneColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                            Text(
                                text = zoneLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (st.accuracy < 0) MaterialTheme.colorScheme.onSurfaceVariant else zoneColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Weak Chapters List or Starter CTA
            if (primaryWeakChapter != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weakChapters.forEach { wc ->
                        val chipColor = if (wc.accuracy < 50) MaterialTheme.colorScheme.error else TrapAmberBright
                        Surface(
                            onClick = { onReviseWeakChapter(wc.chapter, wc.subject) },
                            shape = RoundedCornerShape(10.dp),
                            color = chipColor.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, chipColor.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = chipColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = wc.chapter,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${wc.subject.label} • ${wc.wrongCount} wrong / ${wc.attempted} attempts (${wc.accuracy}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Revise →",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = if (isHindi) "कमज़ोर चैप्टर्स पहचानने के लिए 5 MCQ या एक मिनी-मॉक टेस्ट दें।"
                    else "Attempt a few MCQs or a Mini-Mock test so Prof. NEET can highlight your weakest chapters automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Module 7: Honest Estimated NEET Score & Performance Projection
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("score_projection_card"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "अनुमानित NEET स्कोर (Practice Projection)"
                            else "Estimated NEET Score Projection",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (scoreProjection != null) {
                        val (band, statsPair, gapPair) = scoreProjection
                        val (low, high, mid) = band
                        val (attemptsCount, overallPct) = statsPair
                        val (gapToTarget, weakCount) = gapPair
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$low–$high / 720",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$overallPct% acc • $attemptsCount Qs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (mid / 720f).coerceIn(0f, 1f) },
                            color = when {
                                mid >= 600 -> SuccessEmerald
                                mid >= 450 -> TrapAmberBright
                                else -> MaterialTheme.colorScheme.error
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                        )
                        Text(
                            text = if (gapToTarget > 0) {
                                if (isHindi) "600+ लक्ष्य से लगभग $gapToTarget अंक पीछे • $weakCount कमज़ोर चैप्टर प्राथमिकता में"
                                else "About $gapToTarget marks below 600+ goal • $weakCount weak chapter(s) flagged"
                            } else {
                                if (isHindi) "शानदार! वर्तमान अभ्यास 600+ रेंज में है — सटीकता बनाए रखें।"
                                else "Strong pace! Practice trend is in the 600+ band — maintain consistency."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = if (isHindi) "नोट: यह केवल आपके ऐप अभ्यास का अनुमान है — आधिकारिक रैंक या MBBS सीट की गारंटी नहीं।"
                            else "Estimate based on your app practice only — NOT an official rank or MBBS guarantee.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = if (isHindi) "लाइव स्कोर अनुमान अनलॉक करने के लिए कम से कम 5 MCQ हल करें।"
                            else "Attempt 5+ MCQs to unlock live score estimate (+4/−1 NEET weighting).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = if (isHindi) "यह केवल अभ्यास विश्लेषण है — कोई रैंक/MBBS गारंटी नहीं।"
                            else "Practice analytics only — NOT an official rank or MBBS guarantee.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (primaryWeakChapter != null) {
                    Button(
                        onClick = { onReviseWeakChapter(primaryWeakChapter.chapter, primaryWeakChapter.subject) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("revise_top_weak_topic_button"),
                    ) {
                        Text("Fix Weak Topic", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onOpenDrill,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("heatmap_open_drill_button"),
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (primaryWeakChapter != null) "Drill Again" else "Start 5-Q Drill", maxLines = 1)
                }
            }
        }
    }
}
