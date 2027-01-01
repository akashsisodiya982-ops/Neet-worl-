package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.admin.AdminMonitor
import com.example.auth.GoogleAuthManager
import com.example.billing.BillingManager
import com.example.data.AppUpdateManager
import com.example.data.LocalStudyStore
import com.example.data.MultiAiRouterClient
import com.example.data.NeetSubject
import com.example.data.ProfNeetAiService
import com.example.data.TeachingLanguage
import com.example.ui.components.AdminDashboardScreen
import com.example.ui.components.AiModelSelectorSheet
import com.example.ui.components.AppCheckFixSheet
import com.example.ui.components.ContactPhonePromptDialog
import com.example.ui.components.FormulaVaultSheet
import com.example.ui.components.GoogleLoginGate
import com.example.ui.components.GuidedTourOverlay
import com.example.ui.components.GuidedTourPrefs
import com.example.ui.components.MainAppTourSteps
import com.example.ui.components.PaywallTourSteps
import com.example.ui.components.PrivacyAndAboutSheet
import com.example.ui.components.RevisionToolkitSheet
import com.example.ui.components.SubscriptionPaywallGate
import com.example.ui.components.SubscriptionPaywallSheet
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.VirtualLabScreen
import kotlinx.coroutines.delay
import com.example.ui.screens.DrillScreen
import com.example.ui.screens.MentorChatScreen
import com.example.ui.screens.NcertBooksScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.PdfAudioReaderScreen
import com.example.ui.screens.StudyHomeScreen
import com.example.viewmodel.DataUiState
import com.example.viewmodel.MainTab
import com.example.viewmodel.MasteryViewModel
import com.example.viewmodel.ProfNeetViewModel
import com.example.viewmodel.ToolkitTab

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val Destinations = listOf(
    NavDestination(
        tab = MainTab.STUDY,
        labelRes = R.string.tab_home,
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        testTag = "nav_study",
    ),
    NavDestination(
        tab = MainTab.BOOKS,
        labelRes = R.string.tab_books,
        selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_books",
    ),
    NavDestination(
        tab = MainTab.MENTOR,
        labelRes = R.string.tab_mentor,
        selectedIcon = Icons.Rounded.Forum,
        unselectedIcon = Icons.Outlined.Forum,
        testTag = "nav_mentor",
    ),
    NavDestination(
        tab = MainTab.DRILL,
        labelRes = R.string.tab_drill,
        selectedIcon = Icons.Rounded.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        testTag = "nav_drill",
    ),
    NavDestination(
        tab = MainTab.NOTEBOOK,
        labelRes = R.string.tab_notebook,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_notebook",
    ),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfNeetApp() {
    val context = LocalContext.current
    val sharedStore = remember(context) { LocalStudyStore(context.applicationContext) }
    val coachingStore = remember(context) { com.example.data.CoachingStore(context.applicationContext) }
    val billingManager = remember(context) { BillingManager(context.applicationContext) }
    val subscriptionState by billingManager.state.collectAsStateWithLifecycle()
    val googleAuthManager = remember { GoogleAuthManager() }
    val googleAuthState by googleAuthManager.state.collectAsStateWithLifecycle()
    val adminState by AdminMonitor.state.collectAsStateWithLifecycle()
    val serverContactGateRequired by AdminMonitor.contactGateRequired.collectAsStateWithLifecycle()
    val isAccountBlocked by AdminMonitor.isAccountBlocked.collectAsStateWithLifecycle()
    val blockReason by AdminMonitor.blockReason.collectAsStateWithLifecycle()
    val remoteConfig by AppUpdateManager.appConfig.collectAsStateWithLifecycle()
    val updateNotice by AppUpdateManager.updateNotice.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val vm: ProfNeetViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProfNeetViewModel(
                    localStore = sharedStore,
                    aiService = ProfNeetAiService(),
                )
            }
        },
    )
    val masteryVm: MasteryViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MasteryViewModel(localStore = sharedStore)
            }
        },
    )

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val sessionsState by vm.sessionsState.collectAsStateWithLifecycle()
    val bookmarksState by vm.bookmarksState.collectAsStateWithLifecycle()
    val drillHistoryState by vm.drillHistoryState.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val pendingUserPrompt by vm.pendingUserPrompt.collectAsStateWithLifecycle()
    val chatSendState by vm.chatSendState.collectAsStateWithLifecycle()
    val activeLanguage by vm.activeLanguage.collectAsStateWithLifecycle()
    val activeChapter by vm.activeChapter.collectAsStateWithLifecycle()
    val activeSubject by vm.activeSubject.collectAsStateWithLifecycle()
    val mentorNcertContext by vm.mentorNcertContext.collectAsStateWithLifecycle()
    val drillState by vm.drillState.collectAsStateWithLifecycle()
    val doubtState by vm.doubtState.collectAsStateWithLifecycle()
    val openDoubtTrigger by vm.openDoubtModeTrigger.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()
    val chapterPdfs by vm.chapterPdfs.collectAsStateWithLifecycle()
    val activeReaderChapter by vm.activeReaderChapter.collectAsStateWithLifecycle()
    val readerLinesState by vm.readerLinesState.collectAsStateWithLifecycle()
    val lineExplainState by vm.lineExplainState.collectAsStateWithLifecycle()
    val readerVoiceLanguage by vm.readerVoiceLanguage.collectAsStateWithLifecycle()
    val professorModeEnabled by vm.professorModeEnabled.collectAsStateWithLifecycle()
    val professorSettings by vm.professorSettings.collectAsStateWithLifecycle()
    val readerStudyMode by vm.readerStudyMode.collectAsStateWithLifecycle()
    val pageAnalysisState by vm.pageAnalysisState.collectAsStateWithLifecycle()
    val activeConceptIndex by vm.activeConceptIndex.collectAsStateWithLifecycle()
    val postQuestionState by vm.postQuestionState.collectAsStateWithLifecycle()
    val translatedLines by vm.translatedLines.collectAsStateWithLifecycle()
    val isTranslatingLines by vm.isTranslatingLines.collectAsStateWithLifecycle()
    val cachedExplainIndices by vm.cachedExplainIndices.collectAsStateWithLifecycle()
    val ocrLineBoxes by vm.ocrLineBoxes.collectAsStateWithLifecycle()
    val dailyMission by masteryVm.dailyMission.collectAsStateWithLifecycle()
    val spacedReviews by masteryVm.spacedReviews.collectAsStateWithLifecycle()
    val mockHistory by masteryVm.mockHistory.collectAsStateWithLifecycle()
    val plannerConfig by coachingStore.plannerConfigFlow.collectAsStateWithLifecycle()
    val mistakesList by coachingStore.mistakesFlow.collectAsStateWithLifecycle()
    val focusLogs by coachingStore.focusLogsFlow.collectAsStateWithLifecycle()
    val disciplineSettings by coachingStore.disciplineFlow.collectAsStateWithLifecycle()
    val ntaMockHistory by coachingStore.ntaMocksFlow.collectAsStateWithLifecycle()

    val isInReader = selectedTab == MainTab.BOOKS && activeReaderChapter != null

    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showFormulaVault by remember { mutableStateOf(false) }
    var showVirtualLab by remember { mutableStateOf(false) }
    var showAppCheckSheet by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showPaywallSheet by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var homeToolkitTarget by remember { mutableStateOf<Pair<String, NeetSubject>?>(null) }

    var showMasterPlanner by remember { mutableStateOf(false) }
    var showMistakeDiary by remember { mutableStateOf(false) }
    var showNtaMock by remember { mutableStateOf(false) }
    var showTrapDrills by remember { mutableStateOf(false) }
    var focusVivaInitialTab by remember { mutableStateOf<Int?>(null) }
    var showWeeklyReport by remember { mutableStateOf(false) }
    var showCustomTopicTest by remember { mutableStateOf(false) }
    val customTopicTestStore = remember(context) { com.example.data.CustomTopicTestStore(context) }

    var showLoginPreview by remember { mutableStateOf(false) }
    var showAdminDashboard by remember { mutableStateOf(false) }
    var showAiModelSheet by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        MultiAiRouterClient.ensurePrefsLoaded(context)
    }
    val syncedAttempts = (drillHistoryState as? DataUiState.Success)?.data.orEmpty()
    LaunchedEffect(syncedAttempts.size) {
        if (syncedAttempts.isNotEmpty()) {
            coachingStore.syncWrongDrillsIntoMistakes(syncedAttempts)
        }
    }
    var showSourcePrompt by remember(context) {
        mutableStateOf(AdminMonitor.shouldShowSourcePrompt(context))
    }
    var showContactGate by remember(context) {
        mutableStateOf(AdminMonitor.shouldShowMandatoryContactGate(context))
    }
    var showManualPhoneDialog by remember { mutableStateOf(false) }
    var showPaywallTour by remember(context) {
        mutableStateOf(GuidedTourPrefs.shouldShowPaywallTour(context))
    }
    var showMainTour by remember(context) {
        mutableStateOf(GuidedTourPrefs.shouldShowMainTour(context))
    }

    val isAdminCandidate = AdminMonitor.isAdminEmail(googleAuthState.email)
    val hasAdminAccess = isAdminCandidate && adminState.isVerifiedAdmin

    DisposableEffect(billingManager, googleAuthManager, vm, masteryVm, hasAdminAccess) {
        billingManager.startConnection()
        val gate: () -> Boolean = {
            val allowed = billingManager.hasProAccess() || hasAdminAccess
            if (!allowed) showPaywallSheet = true
            allowed
        }
        vm.onRequireProAccess = gate
        masteryVm.onRequireProAccess = gate
        onDispose {
            vm.onRequireProAccess = null
            masteryVm.onRequireProAccess = null
            billingManager.endConnection()
            googleAuthManager.dispose()
        }
    }

    // Re-check for new APK updates + mandatory contact gate on every app open / foreground resume
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                AppUpdateManager.checkForUpdates(context, forceCheck = true)
                AdminMonitor.syncLocalContactGate(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Check for new APK updates + remote feature kill-switches on startup
    LaunchedEffect(context) {
        AppUpdateManager.checkForUpdates(context, forceCheck = true)
    }

    // Sync server-verified contact requirement into local gate state
    LaunchedEffect(serverContactGateRequired) {
        if (serverContactGateRequired) {
            showContactGate = true
        }
    }

    // Automatically open Update dialog whenever ANY newer APK exists (not just forceUpdate)
    LaunchedEffect(updateNotice, remoteConfig.features.updateBanner) {
        val notice = updateNotice
        if (remoteConfig.features.updateBanner && notice != null && (!notice.dismissed || notice.forceUpdate)) {
            showUpdateDialog = true
        }
    }

    // Try silent Google auto sign-in for returning users on startup (Release builds)
    LaunchedEffect(googleAuthManager) {
        if (!com.example.BuildConfig.DEBUG && !googleAuthState.isAuthenticated) {
            googleAuthManager.attemptAutoSignIn(context)
        }
    }

    // Automatically prefill & verify payment + send heartbeat (verifies phone+city server-side) as soon as Google Sign-In succeeds
    LaunchedEffect(googleAuthState.isAuthenticated, googleAuthState.email) {
        if (googleAuthState.isAuthenticated && googleAuthState.email.isNotBlank()) {
            billingManager.onAccountVerified(googleAuthState.email)
            if (AdminMonitor.isAdminEmail(googleAuthState.email)) {
                AdminMonitor.refreshAdminSummary(silent = true)
            } else {
                AdminMonitor.resetAdminState()
                AdminMonitor.reportUserHeartbeat(
                    context = context,
                    email = googleAuthState.email,
                    displayName = googleAuthState.displayName,
                    force = true,
                )
            }
        } else {
            AdminMonitor.resetAdminState()
        }
    }

    // Periodic expiry check (60s) + live student presence ping (2 min) + automatic Admin refresh (5 min)
    LaunchedEffect(billingManager, isAdminCandidate, googleAuthState.isAuthenticated, googleAuthState.email, selectedTab) {
        var tick = 0
        while (true) {
            delay(60_000L)
            billingManager.checkExpiryNow()
            tick++
            if (isAdminCandidate && tick % 5 == 0) {
                AdminMonitor.refreshAdminSummary(silent = true)
            } else if (!isAdminCandidate && googleAuthState.isAuthenticated && googleAuthState.email.isNotBlank() && tick % 2 == 0) {
                val screenName = when (selectedTab) {
                    MainTab.STUDY -> "Study Home"
                    MainTab.BOOKS -> "NCERT Books"
                    MainTab.MENTOR -> "AI Mentor"
                    MainTab.DRILL -> "MCQ Drill"
                    MainTab.NOTEBOOK -> "Notes"
                }
                AdminMonitor.reportLivePresence(
                    context = context,
                    email = googleAuthState.email,
                    screen = screenName,
                )
            }
        }
    }

    val needsLogin = !com.example.BuildConfig.DEBUG && !googleAuthState.isAuthenticated
    val isLockedBehindPaywall = !com.example.BuildConfig.DEBUG && !subscriptionState.isSubscribed && !hasAdminAccess
    val isGated = needsLogin || isLockedBehindPaywall || showLoginPreview

    LaunchedEffect(isLockedBehindPaywall, googleAuthState.email) {
        if (isLockedBehindPaywall && googleAuthState.email.isNotBlank()) {
            AdminMonitor.reportActivity(
                context = context,
                email = googleAuthState.email,
                screen = "Paywall",
                action = if (subscriptionState.phase == com.example.billing.SubscriptionPhase.RENEWAL_DUE) {
                    "Viewing ₹100 renewal paywall"
                } else {
                    "Viewing ₹10 trial paywall"
                },
            )
        }
    }

    LaunchedEffect(selectedTab, isGated, googleAuthState.email) {
        if (!isGated && googleAuthState.email.isNotBlank()) {
            val tabName = when (selectedTab) {
                MainTab.STUDY -> "Study Home"
                MainTab.BOOKS -> "NCERT Books"
                MainTab.MENTOR -> "AI Mentor"
                MainTab.DRILL -> "MCQ Drill"
                MainTab.NOTEBOOK -> "Notes"
            }
            AdminMonitor.reportActivity(
                context = context,
                email = googleAuthState.email,
                screen = tabName,
                action = "Opened $tabName",
            )
        }
    }

    LaunchedEffect(snackbarMsg) {
        if (!snackbarMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMsg.orEmpty())
            vm.clearSnackbar()
        }
    }

    // Back handler closes reader first, or returns secondary tabs to Study home
    BackHandler(enabled = !isGated && (isInReader || selectedTab != MainTab.STUDY)) {
        if (isInReader) {
            vm.closeChapterReader()
        } else {
            vm.selectTab(MainTab.STUDY)
        }
    }

    if (isAccountBlocked && !isAdminCandidate) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("account_blocked_screen"),
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PrivacyTip,
                    contentDescription = "Account blocked",
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (activeLanguage == TeachingLanguage.HINDI) "अकाउंट ब्लॉक कर दिया गया है" else "Account Access Blocked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = blockReason.ifBlank { "Your access has been blocked by the administrator. Please contact Prof. NEET support." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                )
                OutlinedButton(
                    onClick = {
                        googleAuthManager.signOut(context) {
                            billingManager.clearOnSignOut()
                            AdminMonitor.resetAdminState()
                            AdminMonitor.clearBlockedState()
                        }
                    },
                    modifier = Modifier.testTag("blocked_sign_out_button"),
                ) {
                    Text(if (activeLanguage == TeachingLanguage.HINDI) "साइन आउट करें" else "Sign Out")
                }
            }
        }
        val blockedNotice = updateNotice
        if (showUpdateDialog && blockedNotice != null && remoteConfig.features.updateBanner) {
            UpdateAvailableDialog(
                notice = blockedNotice,
                isHindi = activeLanguage == TeachingLanguage.HINDI,
                onDownloadClick = { AppUpdateManager.openApkDownload(context, blockedNotice.apkDownloadUrl) },
                onDismiss = {
                    showUpdateDialog = false
                    AppUpdateManager.dismissNotice(context, blockedNotice)
                },
            )
        }
        return
    }

    if (needsLogin || showLoginPreview) {
        GoogleLoginGate(
            state = googleAuthState,
            onSignInClick = { googleAuthManager.signInWithGoogle(context) },
            onOpenPrivacy = { showPrivacySheet = true },
            onDismissPreview = if (showLoginPreview && !needsLogin) {
                { showLoginPreview = false }
            } else null,
        )
        if (showPrivacySheet) {
            PrivacyAndAboutSheet(onDismiss = { showPrivacySheet = false })
        }
        val loginNotice = updateNotice
        if (showUpdateDialog && loginNotice != null && remoteConfig.features.updateBanner) {
            UpdateAvailableDialog(
                notice = loginNotice,
                isHindi = activeLanguage == TeachingLanguage.HINDI,
                onDownloadClick = { AppUpdateManager.openApkDownload(context, loginNotice.apkDownloadUrl) },
                onDismiss = {
                    showUpdateDialog = false
                    AppUpdateManager.dismissNotice(context, loginNotice)
                },
            )
        }
        return
    }

    if (isLockedBehindPaywall) {
        Box(modifier = Modifier.fillMaxSize()) {
            SubscriptionPaywallGate(
                state = subscriptionState,
                onOpenCheckout = { ctx ->
                    AdminMonitor.reportActivity(
                        context = ctx,
                        email = googleAuthState.email,
                        screen = "Paywall",
                        action = "Opened ₹10 Trial Checkout",
                        force = true,
                    )
                    billingManager.openCheckout(ctx)
                },
                onVerifyPayment = { id ->
                    AdminMonitor.reportActivity(
                        context = context,
                        email = googleAuthState.email,
                        screen = "Paywall",
                        action = "Tapped Verify Payment",
                    )
                    billingManager.verifySubscription(id)
                },
                onOpenPrivacy = { showPrivacySheet = true },
                verifiedPhoneLabel = googleAuthState.accountLabel.ifBlank { null },
                onChangePhoneSignOut = {
                    googleAuthManager.signOut(context) {
                        billingManager.clearOnSignOut()
                        AdminMonitor.resetAdminState()
                    }
                },
                showSourcePrompt = showSourcePrompt,
                onSelectSource = { src ->
                    showSourcePrompt = false
                    AdminMonitor.saveSourceAndSync(context, src, googleAuthState.email, googleAuthState.displayName)
                },
                onDismissSource = {
                    showSourcePrompt = false
                    AdminMonitor.dismissSourcePrompt(context)
                },
                onOpenGuide = {
                    showPaywallTour = true
                    AdminMonitor.reportActivity(
                        context = context,
                        email = googleAuthState.email,
                        screen = "Paywall Guide",
                        action = "Started step guide",
                    )
                },
                onSubmitUnpaidReason = { reason ->
                    AdminMonitor.reportActivity(
                        context = context,
                        email = googleAuthState.email,
                        screen = "Paywall",
                        action = "Shared unpaid feedback",
                        unpaidReason = reason,
                        force = true,
                    )
                },
            )
            GuidedTourOverlay(
                visible = showPaywallTour && (!showContactGate || isAdminCandidate),
                steps = PaywallTourSteps,
                activeLanguage = activeLanguage,
                onStepChanged = { idx, step ->
                    if (googleAuthState.email.isNotBlank()) {
                        AdminMonitor.reportActivity(
                            context = context,
                            email = googleAuthState.email,
                            screen = "Paywall Guide",
                            action = "Tour Step ${idx + 1}: ${step.titleEn}",
                        )
                    }
                },
                onComplete = {
                    showPaywallTour = false
                    GuidedTourPrefs.markPaywallTourSeen(context)
                },
                onSkip = {
                    showPaywallTour = false
                    GuidedTourPrefs.markPaywallTourSeen(context)
                },
            )
            if (showContactGate && !isAdminCandidate) {
                ContactPhonePromptDialog(
                    activeLanguage = activeLanguage,
                    initialPhone = AdminMonitor.getSavedPhone(context),
                    initialCity = AdminMonitor.getSavedCity(context),
                    initialName = AdminMonitor.getSavedName(context).ifBlank { googleAuthState.displayName },
                    mandatory = true,
                    onSubmit = { phone, city, name ->
                        showContactGate = false
                        AdminMonitor.saveContactAndSync(
                            context = context,
                            email = googleAuthState.email,
                            phoneDigits = phone,
                            city = city,
                            studentName = name,
                        )
                    },
                    onSkip = null,
                )
            }
            val paywallNotice = updateNotice
            if (showUpdateDialog && paywallNotice != null && remoteConfig.features.updateBanner) {
                UpdateAvailableDialog(
                    notice = paywallNotice,
                    isHindi = activeLanguage == TeachingLanguage.HINDI,
                    onDownloadClick = { AppUpdateManager.openApkDownload(context, paywallNotice.apkDownloadUrl) },
                    onDismiss = {
                        showUpdateDialog = false
                        AppUpdateManager.dismissNotice(context, paywallNotice)
                    },
                )
            }
        }
        if (showPrivacySheet) {
            PrivacyAndAboutSheet(onDismiss = { showPrivacySheet = false })
        }
        return
    }

    val profile = (profileState as? DataUiState.Success)?.data
    val sessions = (sessionsState as? DataUiState.Success)?.data.orEmpty()
    val bookmarks = (bookmarksState as? DataUiState.Success)?.data.orEmpty()
    val drillHistory = (drillHistoryState as? DataUiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isInReader) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !isInReader) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        Destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        MainTab.STUDY -> StudyHomeScreen(
                            profile = profile,
                            activeLanguage = activeLanguage,
                            bookmarksCount = bookmarks.size,
                            dailyMission = dailyMission,
                            dueRevisionsCount = spacedReviews.count { it.isDue },
                            drillAttempts = drillHistory,
                            mockHistory = mockHistory,
                            onToggleLanguage = vm::toggleLanguage,
                            onOpenSettings = { showSettingsSheet = true },
                            onOpenMentorWithPrompt = { prompt ->
                                vm.startNewSession()
                                vm.selectTab(MainTab.MENTOR)
                                vm.sendMentorMessage(prompt, null)
                            },
                            onTeachChapter = vm::teachChapter,
                            onOpenDoubtSolver = vm::openDoubtSolver,
                            onOpenDrill = { vm.selectTab(MainTab.DRILL) },
                            onToggleMissionStep = masteryVm::toggleMissionStep,
                            onOpenRevisionToolkit = { topic, subj ->
                                homeToolkitTarget = topic to subj
                            },
                            onOpenFormulaVault = { showFormulaVault = true },
                            onOpenVirtualLab = {
                                showVirtualLab = true
                                if (googleAuthState.email.isNotBlank()) {
                                    AdminMonitor.reportActivity(
                                        context = context,
                                        email = googleAuthState.email,
                                        screen = "Virtual Lab",
                                        action = "Opened 3D Virtual Lab",
                                    )
                                }
                            },
                            onOpenNotebook = { vm.selectTab(MainTab.NOTEBOOK) },
                            subscriptionState = subscriptionState,
                            onOpenSubscription = {
                                billingManager.refreshCatalogAndPurchases()
                                showPaywallSheet = true
                                if (googleAuthState.email.isNotBlank()) {
                                    AdminMonitor.reportActivity(
                                        context = context,
                                        email = googleAuthState.email,
                                        screen = "Paywall",
                                        action = "Opened subscription sheet",
                                    )
                                }
                            },
                            adminAlertCount = if (isAdminCandidate) adminState.badgeAlertCount else 0,
                            updateNotice = updateNotice,
                            showUpdateBanner = remoteConfig.features.updateBanner,
                            onOpenUpdateDialog = { showUpdateDialog = true },
                            onDownloadUpdate = {
                                updateNotice?.let { AppUpdateManager.openApkDownload(context, it.apkDownloadUrl) }
                            },
                            onDismissUpdate = {
                                updateNotice?.let { AppUpdateManager.dismissNotice(context, it) }
                            },
                            onOpenGuide = {
                                showMainTour = true
                                if (googleAuthState.email.isNotBlank()) {
                                    AdminMonitor.reportActivity(
                                        context = context,
                                        email = googleAuthState.email,
                                        screen = "App Guide",
                                        action = "Started main step guide",
                                    )
                                }
                            },
                            pendingMistakesCount = mistakesList.count { !it.isMastered },
                            onOpenMasterPlanner = { showMasterPlanner = true },
                            onOpenMistakeDiary = {
                                coachingStore.syncWrongDrillsIntoMistakes(syncedAttempts)
                                showMistakeDiary = true
                            },
                            onOpenNtaMock = { showNtaMock = true },
                            onOpenTrapDrills = { showTrapDrills = true },
                            onOpenFocusVivaPhoto = { tab -> focusVivaInitialTab = tab },
                            onOpenWeeklyReport = { showWeeklyReport = true },
                            onOpenCustomTopicTest = { showCustomTopicTest = true },
                        )

                        MainTab.BOOKS -> {
                            val chapter = activeReaderChapter
                            if (chapter != null) {
                                PdfAudioReaderScreen(
                                    chapter = chapter,
                                    pdfUriString = chapterPdfs[chapter.id],
                                    initialPageIndex = vm.getLastPageForChapter(chapter.id),
                                    voiceLanguage = readerVoiceLanguage,
                                    professorModeEnabled = professorModeEnabled,
                                    professorSettings = professorSettings,
                                    readerStudyMode = readerStudyMode,
                                    pageAnalysisState = pageAnalysisState,
                                    activeConceptIndex = activeConceptIndex,
                                    postQuestionState = postQuestionState,
                                    translatedLines = translatedLines,
                                    isTranslatingLines = isTranslatingLines,
                                    cachedExplainIndices = cachedExplainIndices,
                                    ocrLineBoxes = ocrLineBoxes,
                                    linesState = readerLinesState,
                                    explainState = lineExplainState,
                                    onBack = vm::closeChapterReader,
                                    onSelectVoiceLanguage = vm::setReaderVoiceLanguage,
                                    onToggleProfessorMode = vm::toggleProfessorMode,
                                    onSelectStudyMode = vm::setReaderStudyMode,
                                    onSelectConcept = vm::selectConcept,
                                    onReanalyzePage = vm::analyzeCurrentPageStructure,
                                    onSubmitPostQuestion = vm::submitPostQuestionAnswer,
                                    onRevealPostQuestion = vm::revealPostQuestionAnswer,
                                    onBookmarkConcept = vm::bookmarkConceptSegment,
                                    onSaveProfessorSettings = vm::updateProfessorSettings,
                                    onTranslatePage = vm::translateCurrentLines,
                                    onAttachPdf = vm::attachPdfToChapter,
                                    onSaveLastPage = vm::saveLastPageForChapter,
                                    onExtractPdfPage = vm::loadLinesFromPdfPage,
                                    onLoadGuidedLines = vm::loadGuidedChapterLines,
                                    onExplainLine = { idx, line, ctx, q ->
                                        if (!remoteConfig.features.pdfAiReader || !remoteConfig.features.geminiDirect) {
                                            vm.showMessage("PDF AI Reader is temporarily paused by Admin to protect daily quota.")
                                        } else {
                                            vm.explainReaderLine(idx, line, ctx, q)
                                        }
                                    },
                                    onBookmarkExplanation = vm::bookmarkLineExplanation,
                                    onShowMessage = vm::showMessage,
                                    activeLanguage = activeLanguage,
                                    masteryVm = masteryVm,
                                    readerVm = vm,
                                    onSaveBookmark = { title, subj, ch, kind, body, trick ->
                                        vm.saveCustomBookmark(title, subj, ch, kind, body, null, trick)
                                    },
                                )
                            } else {
                                NcertBooksScreen(
                                    chapterPdfs = chapterPdfs,
                                    activeLanguage = activeLanguage,
                                    onAttachPdf = vm::attachPdfToChapter,
                                    onOpenChapterReader = vm::openChapterReader,
                                    onShowMessage = vm::showMessage,
                                )
                            }
                        }

                        MainTab.MENTOR -> MentorChatScreen(
                            messages = messages,
                            sessions = sessions,
                            pendingUserPrompt = pendingUserPrompt,
                            chatSendState = chatSendState,
                            activeLanguage = activeLanguage,
                            activeChapter = activeChapter,
                            activeSubject = activeSubject,
                            mentorNcertContext = mentorNcertContext,
                            onConnectNcertChapter = { ch, topic, subj, cls ->
                                vm.attachMentorNcertChapter(ch, topic, subj, cls)
                            },
                            onPickNcertPdf = { uri, start, end ->
                                vm.attachMentorNcertPdf(context, uri, start, end)
                            },
                            onScanNcertPageRange = { start, end ->
                                vm.scanMentorNcertPageRange(context, start, end)
                            },
                            onUpdateNcertTopic = vm::updateMentorNcertTopic,
                            onClearNcertContext = vm::clearMentorNcertContext,
                            onShowMessage = vm::showMessage,
                            onToggleLanguage = vm::toggleLanguage,
                            onSendMessage = { text, bmp ->
                                if (!remoteConfig.features.aiMentor || !remoteConfig.features.geminiDirect) {
                                    vm.showMessage("AI Mentor is temporarily paused by Admin to protect daily quota.")
                                } else {
                                    vm.sendMentorMessage(text, bmp)
                                }
                            },
                            onNewSession = { vm.startNewSession() },
                            onSelectSession = vm::openSession,
                            onDeleteSession = vm::deleteSession,
                            onSaveReplyBookmark = { title, subj, ch, kind, content ->
                                vm.saveCustomBookmark(title, subj, ch, kind, content, null, null)
                            },
                        )

                        MainTab.DRILL -> DrillScreen(
                            drillState = drillState,
                            doubtState = doubtState,
                            openDoubtModeTrigger = openDoubtTrigger,
                            onConsumeDoubtModeTrigger = vm::consumeDoubtModeTrigger,
                            onGenerateDrill = { subj, ch, type, mixed ->
                                if (!remoteConfig.features.drillGenerator || !remoteConfig.features.geminiDirect) {
                                    vm.showMessage("AI Drill Generator is temporarily paused by Admin.")
                                } else {
                                    vm.generateDrill(subj, ch, type, mixedTypes = mixed, isNextInSession = false)
                                }
                            },
                            onNextDrill = {
                                if (!remoteConfig.features.drillGenerator || !remoteConfig.features.geminiDirect) {
                                    vm.showMessage("AI Drill Generator is temporarily paused by Admin.")
                                } else {
                                    vm.nextDrillQuestion()
                                }
                            },
                            onSubmitDrillAnswer = vm::submitDrillAnswer,
                            onBookmarkDrill = vm::bookmarkCurrentDrill,
                            onSolveDoubt = { text, bmp ->
                                if (!remoteConfig.features.doubtSolver || !remoteConfig.features.geminiDirect) {
                                    vm.showMessage("Doubt Solver is temporarily paused by Admin.")
                                } else {
                                    vm.solveDoubt(text, bmp)
                                }
                            },
                            onBookmarkDoubt = vm::bookmarkDoubtResult,
                            activeLanguage = activeLanguage,
                            masteryVm = masteryVm,
                            onShowMessage = vm::showMessage,
                        )

                        MainTab.NOTEBOOK -> NotebookScreen(
                            bookmarks = bookmarks,
                            drillAttempts = drillHistory,
                            spacedReviews = spacedReviews,
                            onToggleMastered = vm::toggleBookmarkMastered,
                            onDeleteBookmark = vm::deleteBookmark,
                            onAddCustomBookmark = vm::saveCustomBookmark,
                            onGradeSpacedReview = masteryVm::gradeSpacedItem,
                            onTagErrorCategory = masteryVm::tagErrorCategory,
                        )
                    }
                }
            }
        }

        GuidedTourOverlay(
            visible = showMainTour && (!showContactGate || isAdminCandidate) && !showManualPhoneDialog,
            steps = MainAppTourSteps,
            activeLanguage = activeLanguage,
            onStepChanged = { idx, step ->
                if (googleAuthState.email.isNotBlank()) {
                    AdminMonitor.reportActivity(
                        context = context,
                        email = googleAuthState.email,
                        screen = "App Guide",
                        action = "Tour Step ${idx + 1}: ${step.titleEn}",
                    )
                }
            },
            onComplete = {
                showMainTour = false
                GuidedTourPrefs.markMainTourSeen(context)
            },
            onSkip = {
                showMainTour = false
                GuidedTourPrefs.markMainTourSeen(context)
            },
        )
    }

    val isMandatoryContactOpen = showContactGate && !isAdminCandidate
    if (isMandatoryContactOpen || showManualPhoneDialog) {
        ContactPhonePromptDialog(
            activeLanguage = activeLanguage,
            initialPhone = AdminMonitor.getSavedPhone(context),
            initialCity = AdminMonitor.getSavedCity(context),
            initialName = AdminMonitor.getSavedName(context).ifBlank {
                googleAuthState.displayName.ifBlank { profile?.displayName.orEmpty() }
            },
            mandatory = isMandatoryContactOpen,
            onSubmit = { phone, city, name ->
                showContactGate = false
                showManualPhoneDialog = false
                AdminMonitor.saveContactAndSync(
                    context = context,
                    email = googleAuthState.email,
                    phoneDigits = phone,
                    city = city,
                    studentName = name,
                )
                vm.showMessage(
                    if (activeLanguage == TeachingLanguage.HINDI) {
                        "धन्यवाद! आपका नाम, नंबर और पता सेव हो गया है।"
                    } else {
                        "Thanks! Your name, mobile number & address are saved."
                    },
                )
            },
            onSkip = if (isMandatoryContactOpen) null else {
                { showManualPhoneDialog = false }
            },
        )
    }

    if (showSettingsSheet) {
        val targetYear = profile?.targetYear ?: 2027L
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = profile?.displayName ?: "Future Doctor",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "APP & AI STUDY MEDIUM (LOCKED)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Set once — all study material, NCERT PDFs, AI explanations & voice follow this medium automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TeachingLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = activeLanguage == lang,
                                    onClick = { vm.setLanguage(lang) },
                                    label = { Text(lang.displayLabel) },
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Lock AI language always",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Never switches away from ${activeLanguage.displayLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = professorSettings.lockLanguage,
                                onCheckedChange = { vm.updateProfessorSettings(professorSettings.copy(lockLanguage = it)) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Read book only (No explain)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Audio reads pages continuously; cross-questions still work",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = professorSettings.voiceReadOnly,
                                onCheckedChange = { vm.updateProfessorSettings(professorSettings.copy(voiceReadOnly = it)) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Auto-sync open PDF page",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Connects AI voice live as you flip pages",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = professorSettings.autoSyncPdfPage,
                                onCheckedChange = { vm.updateProfessorSettings(professorSettings.copy(autoSyncPdfPage = it)) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Pause after each line (for doubts)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Stops Audio AI on each line so you can ask doubts anytime",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = professorSettings.pauseAfterEachLine,
                                onCheckedChange = { vm.updateProfessorSettings(professorSettings.copy(pauseAfterEachLine = it)) },
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TARGET EXAM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "NEET-UG $targetYear",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(onClick = { vm.updateTargetYear(targetYear - 1L) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease target year")
                        }
                        IconButton(onClick = { vm.updateTargetYear(targetYear + 1L) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase target year")
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        billingManager.refreshCatalogAndPurchases()
                        showPaywallSheet = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_subscription_button"),
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            subscriptionState.isSubscribed && subscriptionState.daysRemaining > 0 ->
                                "${subscriptionState.activePlanLabel} (${subscriptionState.daysRemaining} days left)"
                            subscriptionState.isSubscribed ->
                                "Prof. NEET Pro (Active)"
                            subscriptionState.phase == com.example.billing.SubscriptionPhase.RENEWAL_DUE ->
                                "Recharge Monthly (₹100 / month)"
                            else ->
                                "Upgrade to Pro (${subscriptionState.introPriceText})"
                        }
                    )
                }

                if (googleAuthState.isAuthenticated) {
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            googleAuthManager.signOut(context) {
                                billingManager.clearOnSignOut()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_signout_account_button"),
                    ) {
                        Text("Sign Out (${googleAuthState.accountLabel})")
                    }
                }

                val savedPhone = AdminMonitor.getSavedPhone(context)
                val savedCity = AdminMonitor.getSavedCity(context)
                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        showManualPhoneDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_callback_phone_button"),
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (savedPhone.isBlank() || savedCity.isBlank()) {
                            "Update Callback Number & City"
                        } else {
                            "Callback: +91 $savedPhone • $savedCity"
                        },
                    )
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        showAiModelSheet = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_ai_model_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI Model & Live Test (${MultiAiRouterClient.selectedModelShortLabel()})")
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        showMainTour = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_restart_guide_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restart Step-by-Step Guide")
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        showPrivacySheet = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("privacy_policy_button"),
                ) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_privacy_button))
                }

                if (isAdminCandidate || com.example.BuildConfig.DEBUG) {
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showAdminDashboard = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_admin_panel_button"),
                    ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Admin Control Panel")
                        if (adminState.badgeAlertCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge {
                                Text(adminState.badgeAlertCount.coerceAtMost(99).toString())
                            }
                        }
                    }
                }

                if (com.example.BuildConfig.DEBUG) {
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showLoginPreview = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_google_login_button"),
                    ) {
                        Text("Preview Google Login")
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showAppCheckSheet = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Firebase App Check (${com.example.util.activeAppCheckProvider})")
                    }
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        vm.clearAllTestData()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                        .testTag("clear_local_data_button"),
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Local Study Data")
                }
            }
        }
    }

    val toolkitTarget = homeToolkitTarget
    if (toolkitTarget != null) {
        RevisionToolkitSheet(
            topicTitle = toolkitTarget.first,
            subject = toolkitTarget.second,
            pageLines = emptyList(),
            activeLineText = "",
            activeLanguage = activeLanguage,
            initialTab = ToolkitTab.FLOWCHART,
            masteryVm = masteryVm,
            onJumpToLine = null,
            onSaveToNotebook = { title, subj, ch, kind, body, trick ->
                vm.saveCustomBookmark(title, subj, ch, kind, body, null, trick)
            },
            onShowMessage = vm::showMessage,
            onDismiss = { homeToolkitTarget = null },
        )
    }

    if (showFormulaVault) {
        FormulaVaultSheet(
            activeLanguage = activeLanguage,
            masteryVm = masteryVm,
            onShowMessage = vm::showMessage,
            onDismiss = { showFormulaVault = false },
        )
    }

    if (showVirtualLab) {
        VirtualLabScreen(
            isHindi = activeLanguage == TeachingLanguage.HINDI,
            remoteConfig = remoteConfig,
            onOpenRecharge = {
                showVirtualLab = false
                billingManager.refreshCatalogAndPurchases()
                showPaywallSheet = true
            },
            onDismiss = { showVirtualLab = false },
        )
    }

    val activeNotice = updateNotice
    if (showUpdateDialog && activeNotice != null && remoteConfig.features.updateBanner) {
        UpdateAvailableDialog(
            notice = activeNotice,
            isHindi = activeLanguage == TeachingLanguage.HINDI,
            onDownloadClick = { AppUpdateManager.openApkDownload(context, activeNotice.apkDownloadUrl) },
            onDismiss = {
                showUpdateDialog = false
                AppUpdateManager.dismissNotice(context, activeNotice)
            },
        )
    }

    if (showAppCheckSheet) {
        AppCheckFixSheet(onDismiss = { showAppCheckSheet = false })
    }

    if (showPrivacySheet) {
        PrivacyAndAboutSheet(onDismiss = { showPrivacySheet = false })
    }

    if (showAiModelSheet) {
        AiModelSelectorSheet(
            onDismiss = { showAiModelSheet = false },
            onModelSelected = { id ->
                vm.showMessage("AI Model set to: ${MultiAiRouterClient.selectedModelShortLabel(id)}")
            },
        )
    }

    if (showAdminDashboard) {
        AdminDashboardScreen(
            state = adminState,
            onRefresh = { AdminMonitor.refreshAdminSummary(silent = false) },
            onRefreshAi = { AdminMonitor.refreshAiManagement(silent = false) },
            onTestAi = { provider -> AdminMonitor.testAiProviders(provider) },
            onUpdateAiConfig = { patch -> AdminMonitor.updateAiConfig(patch) },
            onRefreshAppConfig = { AdminMonitor.refreshAppConfig(silent = true) },
            onUpdateAppConfig = { patch -> AdminMonitor.updateAppConfig(patch) },
            onRunSelfTest = { AdminMonitor.runLiveSelfTest() },
            onSendTestAlert = { AdminMonitor.sendTestAlert() },
            onManageUser = { id, action, days, planType -> AdminMonitor.manageUser(id, action, days, planType) },
            onResolveAlert = { id, all, clear -> AdminMonitor.resolveAlerts(id, all, clear) },
            onDismiss = { showAdminDashboard = false },
        )
    }

    if (showPaywallSheet) {
        SubscriptionPaywallSheet(
            state = subscriptionState,
            onOpenCheckout = { ctx ->
                AdminMonitor.reportActivity(
                    context = ctx,
                    email = googleAuthState.email,
                    screen = "Paywall",
                    action = "Opened checkout from sheet",
                    force = true,
                )
                billingManager.openCheckout(ctx)
            },
            onVerifyPayment = { id -> billingManager.verifySubscription(id) },
            onDismiss = {
                billingManager.clearTransientMessage()
                showPaywallSheet = false
            },
            onSubmitUnpaidReason = { reason ->
                AdminMonitor.reportActivity(
                    context = context,
                    email = googleAuthState.email,
                    screen = "Paywall",
                    action = "Shared unpaid feedback",
                    unpaidReason = reason,
                    force = true,
                )
            },
        )
    }

    if (showMasterPlanner) {
        val allChapters = remember { coachingStore.allChaptersFlat() }
        com.example.ui.components.MasterPlannerSheet(
            config = plannerConfig,
            daysRemaining = coachingStore.daysUntilExam(plannerConfig.examDateEpochMs),
            todaySlots = coachingStore.buildTodaySlots(spacedReviews.count { it.isDue }),
            allChapters = allChapters,
            isHindi = activeLanguage == TeachingLanguage.HINDI,
            onUpdateConfig = coachingStore::updatePlannerConfig,
            onToggleChapterComplete = coachingStore::toggleChapterComplete,
            onAutoRebalance = {
                coachingStore.autoRebalanceBacklog()
                vm.showMessage("Backlog rebalanced! Today's timetable is fresh & stress-free.")
            },
            onOpenChapterMentor = vm::teachChapter,
            onDismiss = { showMasterPlanner = false },
        )
    }

    if (showMistakeDiary) {
        com.example.ui.components.MistakeDiarySheet(
            mistakes = mistakesList,
            isHindi = activeLanguage == TeachingLanguage.HINDI,
            onUpdateReason = coachingStore::updateMistakeReason,
            onRecordRetest = coachingStore::recordMistakeRetest,
            onDeleteMistake = coachingStore::deleteMistake,
            onAskMentorFix = { m ->
                vm.startNewSession()
                vm.selectTab(MainTab.MENTOR)
                vm.sendMentorMessage(
                    "Explain why I got this wrong (${m.chapter}, NCERT Ref: ${m.ncertRef}):\n${m.questionText}\nCorrect Option: ${m.correctOption}. Give a crisp 1-line trick so I never repeat it.",
                    null,
                )
            },
            onDismiss = { showMistakeDiary = false },
        )
    }

    if (showNtaMock) {
        com.example.ui.components.NtaMockSimulatorSheet(
            history = ntaMockHistory,
            onCompleteMock = { result, wrongMistakes ->
                coachingStore.recordNtaMockResult(result)
                wrongMistakes.forEach(coachingStore::addMistake)
                vm.showMessage("Mock saved! ${wrongMistakes.size} wrong question(s) added to Mistake Diary.")
            },
            onDismiss = { showNtaMock = false },
        )
    }

    if (showTrapDrills) {
        com.example.ui.components.NcertTrapDrillSheet(
            activeLanguage = activeLanguage,
            userEmail = googleAuthState.email,
            onAddMistake = { m ->
                coachingStore.addMistake(m)
                vm.showMessage("Saved to Mistake Diary for 7d/21d retest.")
            },
            onDismiss = { showTrapDrills = false },
        )
    }

    val fvTab = focusVivaInitialTab
    if (fvTab != null) {
        com.example.ui.components.FocusAndVoiceVivaSheet(
            initialTab = fvTab,
            focusLogs = focusLogs,
            onLogFocusSession = { subj, ch, mins ->
                coachingStore.logFocusSession(subj, ch, mins)
                vm.showMessage("Logged ${mins}m focused study on ${subj.shortLabel}!")
            },
            onSolvePhotoDoubt = { prompt, bmp ->
                vm.startNewSession()
                vm.selectTab(MainTab.MENTOR)
                vm.sendMentorMessage(prompt, bmp)
            },
            onDismiss = { focusVivaInitialTab = null },
        )
    }

    if (showWeeklyReport) {
        com.example.ui.components.WeeklyReportSheet(
            studentName = profile?.displayName.orEmpty(),
            report = coachingStore.buildWeeklyReport(),
            shareText = coachingStore.formatWeeklyReportShareText(profile?.displayName.orEmpty()),
            discipline = disciplineSettings,
            onUpdateDiscipline = coachingStore::updateDisciplineSettings,
            onDismiss = { showWeeklyReport = false },
        )
    }

    if (showCustomTopicTest) {
        com.example.ui.components.CustomTopicTestSheet(
            store = customTopicTestStore,
            activeLanguage = activeLanguage,
            onAddMistake = { m -> coachingStore.addMistake(m) },
            onDismiss = { showCustomTopicTest = false },
        )
    }
}
