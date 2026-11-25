package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppNotificationManager
import com.example.domain.CurriculumData
import com.example.ui.MainViewModel
import com.example.ui.components.PumpaktabAppBackground
import com.example.ui.components.PumpaktabLogoBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.UserAvatarBadge
import com.example.ui.screens.CorrespondenceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataSantriScreen
import com.example.ui.screens.FeedAndNotificationsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PenilaianScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalPumpaktabColors
import com.example.ui.theme.PumpaktabTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PumpaktabRoot()
        }
    }
}

private data class NavTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun PumpaktabRoot(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()
    val prefsState by viewModel.prefsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val pendingSyncList by viewModel.pendingSyncList.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val isAuthBusy by viewModel.isAuthBusy.collectAsStateWithLifecycle()
    val students by viewModel.students.collectAsStateWithLifecycle()
    val scoresMap by viewModel.scoresMap.collectAsStateWithLifecycle()
    val checksMap by viewModel.checksMap.collectAsStateWithLifecycle()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val userAccounts by viewModel.userAccounts.collectAsStateWithLifecycle()
    val letterTemplates by viewModel.letterTemplates.collectAsStateWithLifecycle()
    val letterArchives by viewModel.letterArchives.collectAsStateWithLifecycle()
    val recipientReminders by viewModel.recipientReminders.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val menuAccess by viewModel.menuAccess.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // Request POST_NOTIFICATIONS gracefully on Android 13+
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

    PumpaktabTheme(preset = themePreset) {
        val session = activeSession
        if (session == null) {
            Box(modifier = Modifier.fillMaxSize()) {
                LoginScreen(
                    feedPosts = feedPosts,
                    userAccounts = userAccounts,
                    isOnline = isOnline,
                    isSyncing = isSyncing,
                    pendingCount = pendingSyncList.size,
                    biometricEnrolled = prefsState.biometricEnabled,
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
                    NavTabItem("dash", "Dash", Icons.Default.Analytics),
                    NavTabItem("nilai", "Nilai", Icons.Default.EditNote),
                    NavTabItem("data", "Data", Icons.Default.TableView),
                    NavTabItem("surat", "Surat", Icons.Default.MailOutline),
                    NavTabItem("feed", "Feed", Icons.Default.Campaign),
                    NavTabItem("set", "Set", Icons.Default.Settings)
                )
            }
            val allowedIds = menuAccess[session.role] ?: CurriculumData.DEFAULT_MENU_ACCESS[session.role] ?: listOf("dash")
            val visibleNav = remember(allowedIds) { allNav.filter { allowedIds.contains(it.id) } }

            var activeTab by rememberSaveable { mutableStateOf(visibleNav.firstOrNull()?.id ?: "dash") }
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

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 700.dp

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            tonalElevation = 3.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PumpaktabLogoBadge(size = 40.dp, customLogoPath = prefsState.appLogoPath)
                                    UserAvatarBadge(name = session.displayName, photoPath = prefsState.profilePhotoPath, size = 34.dp)
                                    Column {
                                        Text("PUMPAKTAB", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                        Text(
                                            "${session.displayName} • ${session.role}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SyncStatusPill(
                                        isOnline = isOnline,
                                        isSyncing = isSyncing,
                                        pendingCount = pendingSyncList.size,
                                        onClick = { viewModel.syncNow(showToast = true) }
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
                            NavigationBar(
                                modifier = Modifier.navigationBarsPadding(),
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                                tonalElevation = 8.dp
                            ) {
                                visibleNav.forEach { item ->
                                    NavigationBarItem(
                                        selected = activeTab == item.id,
                                        onClick = { activeTab = item.id },
                                        icon = {
                                            if (item.id == "feed" && unreadCount > 0) {
                                                BadgedBox(badge = { Badge { Text("$unreadCount") } }) {
                                                    Icon(item.icon, contentDescription = item.label)
                                                }
                                            } else {
                                                Icon(item.icon, contentDescription = item.label)
                                            }
                                        },
                                        label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("nav_tab_${item.id}")
                                    )
                                }
                            }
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
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Spacer(modifier = Modifier.weight(0.1f))
                                visibleNav.forEach { item ->
                                    NavigationRailItem(
                                        selected = activeTab == item.id,
                                        onClick = { activeTab = item.id },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label) }
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (activeTab) {
                                "dash" -> DashboardScreen(
                                    students = students,
                                    scoresMap = scoresMap,
                                    checksMap = checksMap
                                )
                                "nilai" -> PenilaianScreen(
                                    students = students,
                                    scoresMap = scoresMap,
                                    checksMap = checksMap,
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
                                    onExportDataPdf = viewModel::exportDataSantriPdf,
                                    onExportKartuPdf = viewModel::exportKartuPdf
                                )
                                "surat" -> CorrespondenceScreen(
                                    templates = letterTemplates,
                                    archives = letterArchives,
                                    reminders = recipientReminders,
                                    onImportPdfTemplate = viewModel::importPdfTemplate,
                                    onDeleteTemplate = viewModel::deleteTemplate,
                                    onCreateLetter = viewModel::createAndArchiveLetter,
                                    onAcknowledgeRecipient = viewModel::acknowledgeRecipient,
                                    onSendManualReminder = viewModel::sendManualReminder
                                )
                                "feed" -> FeedAndNotificationsScreen(
                                    session = session,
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
                                    prefs = prefsState,
                                    currentTheme = themePreset,
                                    isOnline = isOnline,
                                    isSyncing = isSyncing,
                                    pendingSyncList = pendingSyncList,
                                    menuAccess = menuAccess,
                                    isKeystoreBacked = viewModel.isKeystoreEncryptionActive(),
                                    onSelectTheme = viewModel::selectTheme,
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
        }
    }
}
