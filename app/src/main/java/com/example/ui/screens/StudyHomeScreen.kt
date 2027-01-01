package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.SubscriptionUiState
import com.example.data.AppUpdateNotice
import com.example.data.DailyMissionState
import com.example.data.DrillAttempt
import com.example.data.MockHistorySummary
import com.example.data.NeetSubject
import com.example.data.NeetSyllabus
import com.example.data.SyllabusChapter
import com.example.data.TeachingLanguage
import com.example.data.UserProfile
import com.example.ui.components.UpdateAvailableBanner
import com.example.ui.components.WeakTopicHeatmapCard
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.ChemistryAccent
import com.example.ui.theme.IvoryBackground
import com.example.ui.theme.OxfordIndigo
import com.example.ui.theme.PhysicsAccent
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SurgicalTealBright
import com.example.ui.theme.TrapAmberBright

@Composable
fun StudyHomeScreen(
    profile: UserProfile?,
    activeLanguage: TeachingLanguage,
    bookmarksCount: Int,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMentorWithPrompt: (String) -> Unit,
    onTeachChapter: (SyllabusChapter) -> Unit,
    onOpenDoubtSolver: () -> Unit,
    onOpenDrill: () -> Unit,
    modifier: Modifier = Modifier,
    dailyMission: DailyMissionState = DailyMissionState(dateKey = ""),
    dueRevisionsCount: Int = 0,
    drillAttempts: List<DrillAttempt> = emptyList(),
    mockHistory: List<MockHistorySummary> = emptyList(),
    onToggleMissionStep: (String) -> Unit = {},
    onOpenRevisionToolkit: (String, NeetSubject) -> Unit = { _, _ -> },
    onOpenFormulaVault: () -> Unit = {},
    onOpenVirtualLab: () -> Unit = {},
    onOpenNotebook: () -> Unit = {},
    subscriptionState: SubscriptionUiState? = null,
    onOpenSubscription: () -> Unit = {},
    adminAlertCount: Int = 0,
    updateNotice: AppUpdateNotice? = null,
    showUpdateBanner: Boolean = true,
    onOpenUpdateDialog: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    pendingMistakesCount: Int = 0,
    onOpenMasterPlanner: () -> Unit = {},
    onOpenMistakeDiary: () -> Unit = {},
    onOpenNtaMock: () -> Unit = {},
    onOpenTrapDrills: () -> Unit = {},
    onOpenFocusVivaPhoto: (Int) -> Unit = {},
    onOpenWeeklyReport: () -> Unit = {},
    onOpenCustomTopicTest: () -> Unit = {},
) {
    var selectedSubject by remember { mutableStateOf(NeetSubject.GENERAL) }
    val filteredChapters = remember(selectedSubject) {
        if (selectedSubject == NeetSubject.GENERAL) {
            NeetSyllabus.chapters
        } else {
            NeetSyllabus.chapters.filter { it.subject == selectedSubject }
        }
    }
    val greetingName = remember(profile?.displayName) {
        profile?.displayName?.split(" ")?.firstOrNull()?.ifBlank { "Doctor" } ?: "Doctor"
    }

    val isHindi = activeLanguage == TeachingLanguage.HINDI
    val isHinglish = activeLanguage == TeachingLanguage.HINGLISH

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar greeting + language chip + settings
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_prof_avatar_1797751750553),
                        contentDescription = stringResource(R.string.cd_prof_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "नमस्ते, $greetingName" else "Namaste, $greetingName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                isHindi -> "NEET-UG ${profile?.targetYear ?: 2027} • हिन्दी माध्यम (लॉक्ड)"
                                isHinglish -> "NEET-UG ${profile?.targetYear ?: 2027} • Hinglish Mode"
                                else -> "NEET-UG ${profile?.targetYear ?: 2027} • English Medium (Locked)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .testTag("home_language_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = stringResource(R.string.cd_language_switch),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = activeLanguage.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenGuide,
                        modifier = Modifier.testTag("home_guide_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "Step by step guide",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (adminAlertCount > 0) {
                                    Badge {
                                        Text(adminAlertCount.coerceAtMost(99).toString())
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (showUpdateBanner && updateNotice != null && !updateNotice.dismissed) {
                item(key = "update_available_banner") {
                    UpdateAvailableBanner(
                        notice = updateNotice,
                        isHindi = isHindi,
                        onOpenDialog = onOpenUpdateDialog,
                        onDownloadClick = onDownloadUpdate,
                        onDismiss = onDismissUpdate,
                    )
                }
            }

            // Editorial Hero Banner
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = OxfordIndigo,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clickable { onOpenMentorWithPrompt("Give me a high-yield 5-minute NEET concept lesson with an examiner trap and a 10-second trick.") }
                        .testTag("hero_study_banner"),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_study_1797751751970),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            OxfordIndigo.copy(alpha = 0.94f),
                                            OxfordIndigo.copy(alpha = 0.65f),
                                            Color.Transparent,
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = TrapAmberBright.copy(alpha = 0.22f),
                            ) {
                                Text(
                                    text = "HIGH-PROFESSOR METHOD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrapAmberBright,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Column(modifier = Modifier.fillMaxWidth(0.76f)) {
                                Text(
                                    text = if (isHindi) "NCERT की गहरी समझ।\nहर ट्रैप पहचानें।" else "Build NCERT depth.\nSpot every trap.",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = IvoryBackground,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isHindi) "मूल सिद्धांत → जुड़ाव → 10-सेकंड परीक्षा ट्रिक" else "First principles → Interlinking → 10-sec exam reflex",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IvoryBackground.copy(alpha = 0.78f),
                                )
                            }
                        }
                    }
                }
            }

            // Live Stats Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMiniCard(
                        label = "ACCURACY",
                        value = "${profile?.accuracyPercent ?: 0}%",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    StatMiniCard(
                        label = "SOLVED",
                        value = "${profile?.questionsSolved ?: 0}",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatMiniCard(
                        label = "STREAK",
                        value = "${profile?.currentStreak ?: 0}",
                        accent = MaterialTheme.colorScheme.tertiary,
                        trailingIcon = Icons.Rounded.LocalFireDepartment,
                        modifier = Modifier.weight(1f),
                    )
                    StatMiniCard(
                        label = "SAVED",
                        value = "$bookmarksCount",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Prof. NEET Pro Plan Strip (₹10 for 10 days → ₹100/month via Google Play)
            if (subscriptionState != null) {
                item {
                    val isPro = subscriptionState.isSubscribed
                    Surface(
                        onClick = onOpenSubscription,
                        shape = RoundedCornerShape(18.dp),
                        color = if (isPro) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isPro) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_pro_plan_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (isPro) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = if (isPro) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPro) {
                                        "Prof. NEET Pro Active"
                                    } else {
                                        "Prof. NEET Pro • ${subscriptionState.introPriceText}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isPro) {
                                        "Unlimited AI Mentor, Drills & PDF Reader unlocked"
                                    } else {
                                        "Then ${subscriptionState.recurringPriceText} • UPI, Card & Net Banking"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isPro) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = if (isPro) "PRO" else "TRY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPro) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Quick Actions Row (4-Part Doubt Solver + Drill)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = if (isHindi) "4-भाग डाउट सॉल्वर" else "4-Part Doubt Solver",
                        subtitle = if (isHindi) "फोटो या प्रश्न डालें, पूरा हल पाएं" else "Paste text or photo for (a)–(d) breakdown",
                        icon = Icons.Rounded.Psychology,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onOpenDoubtSolver,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_doubt_solver_card"),
                    )
                    QuickActionCard(
                        title = if (isHindi) "ट्रैप व A–R अभ्यास" else "Trap, Mock & Lab",
                        subtitle = if (isHindi) "MCQ, मॉक टेस्ट, न्यूमेरिकल व डायग्राम" else "MCQ, +4/−1 Mock, Numerical & Diagram Quiz",
                        icon = Icons.Rounded.Bolt,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onOpenDrill,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_drill_card"),
                    )
                }
            }

            // Daily NEET Mission Planner & Streak + Due Spaced Revisions + AI Revision Toolkit
            item {
                DailyMissionCard(
                    mission = dailyMission,
                    dueRevisionsCount = dueRevisionsCount,
                    isHindi = isHindi,
                    onToggleStep = onToggleMissionStep,
                    onOpenRevision = onOpenNotebook,
                    onOpenToolkit = {
                        val firstChapter = filteredChapters.firstOrNull()
                        onOpenRevisionToolkit(
                            firstChapter?.title ?: "NEET High-Yield Revision",
                            firstChapter?.subject ?: NeetSubject.BIOLOGY,
                        )
                    },
                )
            }

            // Selection Coaching Suite (6 Tools — Replaces Big Coaching)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isHindi) "सेलेक्शन कोचिंग सुइट" else "Selection Coaching Suite",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        onClick = onOpenCustomTopicTest,
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_custom_topic_test_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "कस्टम बल्क टॉपिक टेस्ट (10–50 Qs)" else "Custom Bulk Topic Test (10–50 Qs)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = if (isHindi) "सब्जेक्ट, क्लास, चैप्टर, माइक्रो-टॉपिक व AIIMS+ लेवल चुनें"
                                    else "Pick Subject, Class, Chapter, Micro-Topic & AIIMS+ Level",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open Custom Bulk Topic Test",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionCard(
                            title = if (isHindi) "मास्टर प्लानर" else "Master Planner",
                            subtitle = if (isHindi) "ऑटो-टाइमटेबल व बैकलॉग" else "Countdown & rebalance",
                            icon = Icons.Rounded.CalendarMonth,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenMasterPlanner,
                            modifier = Modifier.weight(1f).testTag("open_master_planner_card"),
                        )
                        QuickActionCard(
                            title = if (isHindi) "मिस्टेक डायरी" else "Mistake Diary",
                            subtitle = if (pendingMistakesCount > 0) "$pendingMistakesCount pending retest" else "Cut negative marks",
                            icon = Icons.Rounded.Psychology,
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onClick = onOpenMistakeDiary,
                            modifier = Modifier.weight(1f).testTag("open_mistake_diary_card"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionCard(
                            title = if (isHindi) "NTA 720 मॉक" else "NTA Mock 720",
                            subtitle = if (isHindi) "180Q क्लॉक व पैलेट" else "180Q/45Q + time tracker",
                            icon = Icons.Rounded.Bolt,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onOpenNtaMock,
                            modifier = Modifier.weight(1f).testTag("open_nta_mock_card"),
                        )
                        QuickActionCard(
                            title = if (isHindi) "NCERT ट्रैप ड्रिल" else "Trap Drills",
                            subtitle = if (isHindi) "A–R व स्टेटमेंट I/II" else "A–R, Statement & Match",
                            icon = Icons.Rounded.Science,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = onOpenTrapDrills,
                            modifier = Modifier.weight(1f).testTag("open_trap_drills_card"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionCard(
                            title = if (isHindi) "फोकस • वाइवा • फोटो" else "Focus & Viva",
                            subtitle = if (isHindi) "50/10 टाइमर, वॉइस व स्नैप" else "Timer, Voice Quiz & Photo",
                            icon = Icons.Rounded.Timer,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = { onOpenFocusVivaPhoto(0) },
                            modifier = Modifier.weight(1f).testTag("open_focus_viva_card"),
                        )
                        QuickActionCard(
                            title = if (isHindi) "रिपोर्ट व अलर्ट" else "Report & Alerts",
                            subtitle = if (isHindi) "वीकली कार्ड व रिमाइंडर" else "Share card & reminders",
                            icon = Icons.Rounded.Assessment,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = onOpenWeeklyReport,
                            modifier = Modifier.weight(1f).testTag("open_weekly_report_card"),
                        )
                    }
                }
            }

            // Formula & Named Reaction Pocket Vault Quick Banner
            item {
                Surface(
                    onClick = onOpenFormulaVault,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_formula_vault_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Functions,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "फॉर्मूला व नेम्ड रिएक्शन वॉल्ट" else "Formula & Reaction Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = if (isHindi) "38+ NCERT फॉर्मूले, रिएक्शंस, ऑडियो रिकैप व AI कार्ड्स"
                                else "38+ offline NCERT formulas, reactions, audio & AI expand",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open Formula & Reaction Vault",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // Interactive Virtual Lab Banner (Module 9: Live Biology & Physics Sims)
            item {
                Surface(
                    onClick = onOpenVirtualLab,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_virtual_lab_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "इंटरएक्टिव वर्चुअल लैब (6 सिम्स)" else "Interactive Virtual Lab (6 Sims)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = if (isHindi) "हार्ट, सेल, DNA, ओम का नियम, लेंस रे-डायग्राम व प्रोजेक्टाइल"
                                else "Heart, Cell, DNA, Ohm's Law, Thin Lens & Projectile",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open Interactive Virtual Lab",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Weak-Topic Heatmap & Smart NEET-UG Exam Countdown
            item {
                WeakTopicHeatmapCard(
                    targetYear = profile?.targetYear ?: 2027L,
                    drillAttempts = drillAttempts,
                    mockHistory = mockHistory,
                    isHindi = isHindi,
                    onReviseWeakChapter = { chapter, subj ->
                        onOpenRevisionToolkit(chapter, subj)
                    },
                    onOpenDrill = onOpenDrill,
                )
            }

            // Instant Starter Prompts
            item {
                Text(
                    text = if (isHindi) "प्रो. नीट से अभी पूछें" else "Ask Prof. NEET Now",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(NeetSyllabus.starterPrompts) { prompt ->
                        Surface(
                            onClick = { onOpenMentorWithPrompt(prompt) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.widthIn(max = 260.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // High-Yield NCERT Chapters filter header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isHindi) "महत्वपूर्ण NCERT अध्याय" else "High-Yield NCERT Chapters",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NeetSubject.entries) { subj ->
                            val selected = selectedSubject == subj
                            FilterChip(
                                selected = selected,
                                onClick = { selectedSubject = subj },
                                label = { Text(subj.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.testTag("subject_chip_${subj.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Chapter cards
            items(filteredChapters, key = { it.id }) { chapter ->
                ChapterCard(
                    chapter = chapter,
                    onClick = { onTeachChapter(chapter) },
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(contentColor.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DailyMissionCard(
    mission: DailyMissionState,
    dueRevisionsCount: Int,
    isHindi: Boolean,
    onToggleStep: (String) -> Unit,
    onOpenRevision: () -> Unit,
    onOpenToolkit: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "आज का NEET मिशन" else "Daily NEET Mission",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${mission.completedCount}/4 complete • ${mission.dailyStreakDays} day streak",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                if (dueRevisionsCount > 0) {
                    Surface(
                        onClick = onOpenRevision,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "$dueRevisionsCount Due",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { mission.completedCount / 4f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
            )
            val steps = listOf(
                Triple("read", if (isHindi) "1 NCERT पेज लाइन-बाय-लाइन पढ़ें" else "Read 1 NCERT page line-by-line", mission.readPdfDone),
                Triple("mcq", if (isHindi) "MCQs / मॉक टेस्ट अभ्यास करें" else "Solve practice MCQs or Mini-Mock", mission.practiceMcqsDone),
                Triple("rev", if (isHindi) "1–3–7–21 दिन रिवीज़न पूरा करें" else "Clear due spaced revisions", mission.spacedReviewDone),
                Triple("flow", if (isHindi) "फ्लोचार्ट / ट्रिक्स से दोहराएं" else "Revise with flowchart & mnemonics", mission.flowchartOrTrickDone),
            )
            steps.forEach { (key, label, done) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleStep(key) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (done) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (done) FontWeight.Normal else FontWeight.Medium,
                    )
                }
            }
            Surface(
                onClick = onOpenToolkit,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "AI फ्लोचार्ट, ट्रिक्स, फ्लैशकार्ड व ऑडियो रीकैप खोलें" else "Open Flowcharts, Mnemonics, Flashcards & Audio Recap",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ChapterCard(
    chapter: SyllabusChapter,
    onClick: () -> Unit,
) {
    val accent = when (chapter.subject) {
        NeetSubject.PHYSICS -> PhysicsAccent
        NeetSubject.CHEMISTRY -> ChemistryAccent
        NeetSubject.BIOLOGY -> BiologyAccent
        NeetSubject.GENERAL -> SurgicalTealBright
    }
    val icon = when (chapter.subject) {
        NeetSubject.PHYSICS -> Icons.Rounded.Bolt
        NeetSubject.CHEMISTRY -> Icons.Rounded.Science
        NeetSubject.BIOLOGY -> Icons.Rounded.Biotech
        NeetSubject.GENERAL -> Icons.AutoMirrored.Rounded.MenuBook
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chapter_card_${chapter.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${chapter.subject.label} • ${chapter.branch} • Class ${chapter.classLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        text = chapter.ncertRef,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.10f),
                ) {
                    Text(
                        text = chapter.weightage,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(15.dp).padding(top = 1.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Trap: ${chapter.trapPreview}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}
