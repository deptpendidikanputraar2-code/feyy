package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppNotificationManager
import com.example.domain.CurriculumData
import com.example.ui.MainViewModel
import com.example.ui.components.GlowingAnimatedLogoBadge
import com.example.ui.components.PumpaktabAppBackground
import com.example.ui.components.PumpaktabBottomNavBar
import com.example.ui.components.PumpaktabLogoBadge
import com.example.ui.components.PumpaktabNavTabItem
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.UserAvatarBadge
import com.example.ui.screens.CorrespondenceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataSantriScreen
import com.example.ui.screens.FeedAndNotificationsScreen
import com.example.ui.screens.KeuanganScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OperasionalScreen
import com.example.ui.screens.PenilaianScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalPumpaktabColors
import com.example.ui.theme.PumpaktabTheme
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PumpaktabRoot()
        }
    }
}

@Composable
fun PumpaktabRoot(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()
    val prefsState by viewModel.prefsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val pendingSyncList by viewModel.pendingSyncList.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val currentUserPhotoPath by viewModel.currentUserPhotoPath.collectAsStateWithLifecycle()
    val userPhotosMap by viewModel.userPhotosMap.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val isAuthBusy by viewModel.isAuthBusy.collectAsStateWithLifecycle()
    val students by viewModel.students.collectAsStateWithLifecycle()
    val scoresMap by viewModel.scoresMap.collectAsStateWithLifecycle()
    val checksMap by viewModel.checksMap.collectAsStateWithLifecycle()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val userAccounts by viewModel.userAccounts.collectAsStateWithLifecycle()
    val letterTemplates by viewModel.letterTemplates.collectAsStateWithLifecycle()
    val templateConfigs by viewModel.templateConfigs.collectAsStateWithLifecycle()
    val letterArchives by viewModel.letterArchives.collectAsStateWithLifecycle()
    val recipientReminders by viewModel.recipientReminders.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val menuAccess by viewModel.menuAccess.collectAsStateWithLifecycle()
    val muhafadzohLimits by viewModel.muhafadzohLimits.collectAsStateWithLifecycle()
    val taftisyCurriculum by viewModel.taftisyCurriculum.collectAsStateWithLifecycle()
    val examSchedules by viewModel.examSchedules.collectAsStateWithLifecycle()
    val examinerAssignments by viewModel.examinerAssignments.collectAsStateWithLifecycle()
    val officerAttendance by viewModel.officerAttendance.collectAsStateWithLifecycle()
    val studentAttendance by viewModel.studentAttendance.collectAsStateWithLifecycle()
    val attendanceTimePolicy by viewModel.attendanceTimePolicy.collectAsStateWithLifecycle()
    val juknisDocuments by viewModel.juknisDocuments.collectAsStateWithLifecycle()
    val financeTransactions by viewModel.financeTransactions.collectAsStateWithLifecycle()
    val financeSummary by viewModel.financeSummary.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1900L)
        showSplash = false
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(activeSession) {
        if (activeSession != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!AppNotificationManager.hasNotificationPermission(context)) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PumpaktabTheme(preset = themePreset) {
        val session = activeSession
        Box(modifier = Modifier.fillMaxSize()) {
            if (session == null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LoginScreen(
                        feedPosts = feedPosts,
                        userAccounts = userAccounts,
                        userPhotosMap = userPhotosMap,
                        isOnline = isOnline,
                        isSyncing = isSyncing,
                        pendingCount = pendingSyncList.size,
                        biometricEnrolled = prefsState.biometricEnabled,
                        lastSignedInAccountKey = prefsState.lastSignedInAccountKey,
                        authError = authError,
                        isAuthBusy = isAuthBusy,
                        currentTheme = themePreset,
                        appLogoPath = prefsState.appLogoPath,
                        appBackgroundPath = prefsState.appBackgroundPath,
                        onSelectTheme = viewModel::selectTheme,
                        onSyncClick = { viewModel.syncNow(showToast = true) },
                        onClearAuthError = viewModel::clearAuthError,
                        onSignIn = viewModel::signIn,
                        onRegister = viewModel::registerAccount,
                        onBiometricSuccess = viewModel::signInWithBiometricSuccess
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)
                    )
                }
            } else {
                val allNav = remember {
                    listOf(
                        PumpaktabNavTabItem("dash", "Dash", Icons.Default.Analytics),
                        PumpaktabNavTabItem("nilai", "Nilai", Icons.Default.EditNote),
                        PumpaktabNavTabItem("data", "Data", Icons.Default.TableView),
                        PumpaktabNavTabItem("agenda", "Agenda", Icons.Default.EventNote),
                        PumpaktabNavTabItem("keuangan", "Kas", Icons.Default.AccountBalanceWallet),
                        PumpaktabNavTabItem("surat", "Surat", Icons.Default.MailOutline),
                        PumpaktabNavTabItem("feed", "Feed", Icons.Default.Campaign),
                        PumpaktabNavTabItem("set", "Set", Icons.Default.Settings)
                    )
                }
                val allowedIds = menuAccess[session.role] ?: CurriculumData.DEFAULT_MENU_ACCESS[session.role] ?: listOf("dash")
                val visibleNav = remember(allowedIds) { allNav.filter { allowedIds.contains(it.id) } }

                var activeTab by rememberSaveable { mutableStateOf(visibleNav.firstOrNull()?.id ?: "dash") }
                var operasionalInitialSubTab by rememberSaveable { mutableStateOf(0) }
                LaunchedEffect(visibleNav) {
                    if (visibleNav.none { it.id == activeTab }) {
                        activeTab = visibleNav.firstOrNull()?.id ?: "dash"
                    }
                }

                if (activeTab != (visibleNav.firstOrNull()?.id ?: "dash")) {
                    BackHandler {
                        activeTab = visibleNav.firstOrNull()?.id ?: "dash"
                    }
                }

                val semantic = LocalPumpaktabColors.current
                var showEditProfileDialog by remember { mutableStateOf(false) }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 700.dp
                    val isCompactTopBar = maxWidth < 560.dp
                    val isVeryNarrow = maxWidth < 365.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(
                                    alpha = if (semantic.isGlass) 0.78f else 0.96f
                                ),
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                tonalElevation = if (semantic.isGlass) 0.dp else 3.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(
                                            horizontal = if (isVeryNarrow) 10.dp else 14.dp,
                                            vertical = 8.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(if (isVeryNarrow) 6.dp else 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        PumpaktabLogoBadge(
                                            size = if (isVeryNarrow) 34.dp else 38.dp,
                                            customLogoPath = prefsState.appLogoPath
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { showEditProfileDialog = true }
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                .testTag("topbar_edit_profile")
                                        ) {
                                            UserAvatarBadge(
                                                name = session.displayName,
                                                photoPath = currentUserPhotoPath,
                                                size = if (isVeryNarrow) 30.dp else 34.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "PUMPAKTAB",
                                                    style = if (isVeryNarrow) {
                                                        MaterialTheme.typography.titleSmall
                                                    } else {
                                                        MaterialTheme.typography.titleMedium
                                                    },
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = "${session.displayName} • ${session.role}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = "Ubah Profil",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        SyncStatusPill(
                                            isOnline = isOnline,
                                            isSyncing = isSyncing,
                                            pendingCount = pendingSyncList.size,
                                            onClick = { viewModel.syncNow(showToast = true) },
                                            compact = isCompactTopBar
                                        )
                                        IconButton(
                                            onClick = { activeTab = "feed" },
                                            modifier = Modifier.testTag("top_notifications_button")
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadCount > 0) {
                                                        Badge { Text("$unreadCount") }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.Notifications, contentDescription = "Notifikasi")
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.signOut() },
                                            modifier = Modifier.testTag("top_logout_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        },
                        bottomBar = {
                            if (!useNavRail && visibleNav.isNotEmpty()) {
                                PumpaktabBottomNavBar(
                                    items = visibleNav,
                                    activeTabId = activeTab,
                                    unreadCount = unreadCount,
                                    isGlassTheme = semantic.isGlass,
                                    onSelectTab = { activeTab = it }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            PumpaktabAppBackground(
                                backgroundPath = prefsState.appBackgroundPath,
                                isDarkTheme = themePreset.isDark
                            )
                            Row(modifier = Modifier.fillMaxSize()) {
                                if (useNavRail && visibleNav.isNotEmpty()) {
                                    NavigationRail(
                                        modifier = Modifier.fillMaxHeight(),
                                        containerColor = MaterialTheme.colorScheme.surface.copy(
                                            alpha = if (semantic.isGlass) 0.78f else 1f
                                        )
                                    ) {
                                        Spacer(modifier = Modifier.weight(0.1f))
                                        visibleNav.forEach { item ->
                                            NavigationRailItem(
                                                selected = activeTab == item.id,
                                                onClick = { activeTab = item.id },
                                                icon = { Icon(item.icon, contentDescription = item.label) },
                                                label = { Text(item.label, maxLines = 1) }
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }

                                Box(
                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                                        when (activeTab) {
                                        "dash" -> DashboardScreen(
                                            students = students,
                                            scoresMap = scoresMap,
                                            checksMap = checksMap,
                                            taftisyCurriculum = taftisyCurriculum
                                        )
                                        "nilai" -> PenilaianScreen(
                                            students = students,
                                            scoresMap = scoresMap,
                                            checksMap = checksMap,
                                            muhafadzohLimits = muhafadzohLimits,
                                            taftisyCurriculum = taftisyCurriculum,
                                            canEditLimits = session.role in listOf("Admin", "Panitia") && allowedIds.contains("agenda"),
                                            onOpenEditLimits = {
                                                operasionalInitialSubTab = 4
                                                activeTab = "agenda"
                                            },
                                            onUpdateScore = viewModel::updateDraftScore,
                                            onUpdateCheck = viewModel::updateDraftCheck,
                                            onMarkAllTam = viewModel::markAllChecksTam,
                                            onSaveBulk = viewModel::savePenilaianBulk,
                                            onExportBlangko = viewModel::exportBlangkoPdf
                                        )
                                        "data" -> DataSantriScreen(
                                            students = students,
                                            scoresMap = scoresMap,
                                            checksMap = checksMap,
                                            taftisyCurriculum = taftisyCurriculum,
                                            onExportDataPdf = viewModel::exportDataSantriPdf,
                                            onExportKartuPdf = viewModel::exportKartuPdf
                                        )
                                        "agenda" -> OperasionalScreen(
                                            session = session,
                                            initialSubTab = operasionalInitialSubTab,
                                            muhafadzohLimits = muhafadzohLimits,
                                            taftisyCurriculum = taftisyCurriculum,
                                            examSchedules = examSchedules,
                                            examinerAssignments = examinerAssignments,
                                            officerAttendance = officerAttendance,
                                            students = students,
                                            studentAttendance = studentAttendance,
                                            attendanceTimePolicy = attendanceTimePolicy,
                                            juknisDocuments = juknisDocuments,
                                            onSaveMuhafadzohLimit = viewModel::saveMuhafadzohLimit,
                                            onDeleteMuhafadzohLimit = viewModel::deleteMuhafadzohLimit,
                                            onResetMuhafadzohLimits = viewModel::resetMuhafadzohLimits,
                                            onSaveTaftisyCurriculum = viewModel::saveTaftisyCurriculum,
                                            onDeleteTaftisyCurriculum = viewModel::deleteTaftisyCurriculum,
                                            onResetTaftisyCurriculum = viewModel::resetTaftisyCurriculum,
                                            onSaveSchedule = viewModel::saveExamSchedule,
                                            onDeleteSchedule = viewModel::deleteExamSchedule,
                                            onSaveAssignment = viewModel::saveExaminerAssignment,
                                            onDeleteAssignment = viewModel::deleteExaminerAssignment,
                                            onSaveAttendanceTimePolicy = viewModel::saveAttendanceTimePolicy,
                                            onRecordAttendance = viewModel::recordOfficerAttendance,
                                            onMarkAllPresent = viewModel::markAllOfficersPresent,
                                            onRecordStudentAttendance = viewModel::recordStudentAttendance,
                                            onRecordStudentAttendanceBatch = { batch, dt, ph, st, note, scanT, lateMin ->
                                                viewModel.recordStudentAttendanceBatch(
                                                    targetStudents = batch,
                                                    sessionDate = dt,
                                                    phase = ph,
                                                    status = st,
                                                    notes = note,
                                                    scanTimeText = scanT,
                                                    lateMinutes = lateMin,
                                                    emitToast = false
                                                )
                                            },
                                            onMarkAllStudentsPresent = viewModel::markAllStudentsPresent,
                                            onExportStudentBarcodeCardsPdf = viewModel::exportStudentBarcodeCardsPdf,
                                            onExportStudentAttendanceRecapPdf = viewModel::exportStudentAttendanceRecapPdf,
                                            onUploadJuknisPdf = viewModel::uploadJuknisPdf,
                                            onDeleteJuknisDocument = viewModel::deleteJuknisDocument,
                                            onOpenOrDownloadJuknis = viewModel::openOrDownloadJuknis,
                                            onExportAttendanceRecapPdf = viewModel::exportAttendanceRecapPdf,
                                            onExportOfficerQrCardsPdf = viewModel::exportOfficerQrCardsPdf
                                        )
                                        "keuangan" -> KeuanganScreen(
                                            session = session,
                                            transactions = financeTransactions,
                                            summary = financeSummary,
                                            onSaveTransaction = viewModel::saveFinanceTransaction,
                                            onDeleteTransaction = viewModel::deleteFinanceTransaction,
                                            onExportPdf = viewModel::exportFinanceReportPdf
                                        )
                                        "surat" -> CorrespondenceScreen(
                                            templates = letterTemplates,
                                            templateConfigs = templateConfigs,
                                            archives = letterArchives,
                                            reminders = recipientReminders,
                                            onImportPdfTemplate = viewModel::importPdfTemplate,
                                            onUpdateTemplate = viewModel::updateLetterTemplate,
                                            onDeleteTemplate = viewModel::deleteTemplate,
                                            onCreateLetter = viewModel::createAndArchiveLetter,
                                            onAcknowledgeRecipient = viewModel::acknowledgeRecipient,
                                            onSendManualReminder = viewModel::sendManualReminder
                                        )
                                        "feed" -> FeedAndNotificationsScreen(
                                            session = session,
                                            currentUserPhotoPath = currentUserPhotoPath,
                                            userPhotosMap = userPhotosMap,
                                            feedPosts = feedPosts,
                                            notifications = notifications,
                                            unreadCount = unreadCount,
                                            onPostFeed = viewModel::postFeed,
                                            onToggleLike = viewModel::toggleLike,
                                            onAddComment = viewModel::addComment,
                                            onMarkNotificationsRead = viewModel::markNotificationsRead
                                        )
                                        "set" -> SettingsScreen(
                                            session = session,
                                            currentUserPhotoPath = currentUserPhotoPath,
                                            prefs = prefsState,
                                            currentTheme = themePreset,
                                            isOnline = isOnline,
                                            isSyncing = isSyncing,
                                            pendingSyncList = pendingSyncList,
                                            menuAccess = menuAccess,
                                            isKeystoreBacked = viewModel.isKeystoreEncryptionActive(),
                                            onSelectTheme = viewModel::selectTheme,
                                            onUpdateProfileName = viewModel::updateProfileName,
                                            onUpdateVisualAsset = viewModel::updateCustomVisual,
                                            onResetVisualAsset = viewModel::resetCustomVisual,
                                            onToggleBiometric = viewModel::toggleBiometric,
                                            onSyncNow = { viewModel.syncNow(showToast = true) },
                                            onToggleMenuAccess = viewModel::toggleMenuAccess,
                                            onUpdateLoadingText = viewModel::updateLoadingText,
                                            onResetRolePassword = viewModel::resetRolePassword
                                        )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showEditProfileDialog) {
                        EditProfileDialog(
                            displayName = session.displayName,
                            role = session.role,
                            photoPath = currentUserPhotoPath,
                            onPickPhoto = { uri -> viewModel.updateCustomVisual("profilePhoto", uri) },
                            onResetPhoto = { viewModel.resetCustomVisual("profilePhoto") },
                            onSaveName = { newName ->
                                viewModel.updateProfileName(newName)
                                showEditProfileDialog = false
                            },
                            onDismiss = { showEditProfileDialog = false }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut(animationSpec = tween(durationMillis = 420))
            ) {
                AnimatedSplashOverlay(
                    customLogoPath = prefsState.appLogoPath,
                    loadingText = prefsState.loadingText,
                    appBackgroundPath = prefsState.appBackgroundPath,
                    isDarkTheme = themePreset.isDark,
                    onSkip = { showSplash = false }
                )
            }
        }
    }
}

@Composable
private fun AnimatedSplashOverlay(
    customLogoPath: String,
    loadingText: String,
    appBackgroundPath: String,
    isDarkTheme: Boolean,
    onSkip: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onSkip)
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        PumpaktabAppBackground(
            backgroundPath = appBackgroundPath,
            isDarkTheme = isDarkTheme
        )
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlowingAnimatedLogoBadge(
                size = 112.dp,
                customLogoPath = customLogoPath
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "PUMPAKTAB",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 30.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Madrasah Diniyyah Al-Rifa'ie 2",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Text(
                text = loadingText.ifBlank { "Menyiapkan Data PUMPAKTAB..." },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            LinearProgressIndicator(
                modifier = Modifier
                    .width(180.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
            )
        }
    }
}

@Composable
private fun EditProfileDialog(
    displayName: String,
    role: String,
    photoPath: String,
    onPickPhoto: (android.net.Uri) -> Unit,
    onResetPhoto: () -> Unit,
    onSaveName: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickPhoto(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Profil Pengguna", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Role: $role", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                UserAvatarBadge(name = nameDraft.ifBlank { displayName }, photoPath = photoPath, size = 76.dp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("dialog_pick_profile_photo")
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ubah Foto")
                    }
                    if (photoPath.isNotBlank()) {
                        TextButton(onClick = onResetPhoto) {
                            Text("Reset Foto", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Nama Profil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_profile_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                Button(
                    onClick = { onSaveName(nameDraft) },
                    enabled = nameDraft.trim().length >= 2,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_save_profile"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Simpan Perubahan Profil", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
