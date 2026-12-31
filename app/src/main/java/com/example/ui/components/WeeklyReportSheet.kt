package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.coaching.MentorReminderScheduler
import com.example.data.DisciplineSettings
import com.example.data.WeeklyReportSnapshot
import com.example.ui.theme.SuccessEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReportSheet(
    studentName: String,
    report: WeeklyReportSnapshot,
    shareText: String,
    discipline: DisciplineSettings,
    onUpdateDiscipline: (DisciplineSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var permNote by remember { mutableStateOf("") }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permNote = if (granted) "Notifications allowed! Daily reminders scheduled." else "Notification permission denied in system settings."
        if (granted) {
            MentorReminderScheduler.applySettings(context, discipline)
        }
    }

    fun applyToggle(next: DisciplineSettings) {
        onUpdateDiscipline(next)
        val anyEnabled = next.morningReminderEnabled || next.revisionReminderEnabled || next.sundayMockReminderEnabled
        if (anyEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        MentorReminderScheduler.applySettings(context, next)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("weekly_report_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Weekly Report & Mentor Alerts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Accountability card for ${studentName.ifBlank { "you & parents" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close weekly report")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Report Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(report.readinessBand, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                            Text(report.readinessNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            HorizontalDivider()
                            val hrs = report.focusMinutes7d / 60
                            val mins = report.focusMinutes7d % 60
                            Text("• Focus Time (7 days): ${hrs}h ${mins}m  (Today: ${report.focusMinutesToday}m)", style = MaterialTheme.typography.bodyMedium)
                            Text("• Syllabus Completed: ${report.chaptersCompletedTotal} / ${report.totalSyllabusChapters} chapters", style = MaterialTheme.typography.bodyMedium)
                            Text("• Mocks Attempted (7d): ${report.mockCount7d}  •  Best Score: ${report.bestMockPercent}%", style = MaterialTheme.typography.bodyMedium)
                            Text("• Mistakes Mastered: ${report.masteredMistakes}  •  Pending: ${report.pendingMistakes}", style = MaterialTheme.typography.bodyMedium)
                            Text("• Negative Marks Recorded: −${report.negativeMarksLostTotal}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            Text("• Weakest Area: ${report.weakestSubject}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Surface(shape = RoundedCornerShape(10.dp), color = SuccessEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                                Text("Next Best Move: ${report.recommendedFocus}", style = MaterialTheme.typography.labelLarge, color = SuccessEmerald, modifier = Modifier.padding(10.dp))
                            }
                            Button(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Prof. NEET Weekly Study Report")
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "Share Weekly Report")) }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("share_weekly_report_button"),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Report Card (Parents / WhatsApp)")
                            }
                        }
                    }
                }

                // Discipline Reminders Card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Strict Mentor Reminders (Free Local)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            ReminderToggleRow(
                                title = "Morning Target Alarm (7:00 AM)",
                                subtitle = "Reminds you to start Bio NCERT + Physics slots",
                                checked = discipline.morningReminderEnabled,
                                onCheckedChange = { applyToggle(discipline.copy(morningReminderEnabled = it)) },
                            )
                            ReminderToggleRow(
                                title = "Evening Revision & Mistake Ping (7:30 PM)",
                                subtitle = "20-min Mistake Diary & Spaced Revision alert",
                                checked = discipline.revisionReminderEnabled,
                                onCheckedChange = { applyToggle(discipline.copy(revisionReminderEnabled = it)) },
                            )
                            ReminderToggleRow(
                                title = "Sunday 2:00 PM NTA Mock Alert",
                                subtitle = "Exact real NEET exam-slot practice reminder",
                                checked = discipline.sundayMockReminderEnabled,
                                onCheckedChange = { applyToggle(discipline.copy(sundayMockReminderEnabled = it)) },
                            )
                            if (permNote.isNotBlank()) {
                                Text(permNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        MentorReminderScheduler.postInstantTestNotification(context)
                                        permNote = "Test mentor notification sent!"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text("Send Test Reminder Now")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
