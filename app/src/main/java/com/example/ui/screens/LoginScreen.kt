package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.core.BiometricAuthHelper
import com.example.core.FeedTimeFormatter
import com.example.data.BiometricSessionPolicy
import com.example.data.local.FeedPostEntity
import com.example.data.local.UserAccountEntity
import com.example.domain.CurriculumData
import com.example.ui.components.GlowingAnimatedLogoBadge
import com.example.ui.components.PumpaktabAppBackground
import com.example.ui.components.PumpaktabCard
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.ThemePickerSheet
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalPumpaktabColors
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LoginScreen(
    feedPosts: List<FeedPostEntity>,
    userAccounts: List<UserAccountEntity>,
    userPhotosMap: Map<String, String> = emptyMap(),
    isOnline: Boolean,
    isSyncing: Boolean,
    pendingCount: Int,
    biometricEnrolled: Boolean,
    lastSignedInAccountKey: String = "",
    authError: String?,
    isAuthBusy: Boolean,
    currentTheme: AppThemePreset,
    appLogoPath: String,
    appBackgroundPath: String,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSyncClick: () -> Unit,
    onClearAuthError: () -> Unit,
    onSignIn: (String, String, Boolean?) -> Unit,
    onRegister: (String, String, String, Boolean) -> Unit,
    onBiometricSuccess: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val semantic = LocalPumpaktabColors.current

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale("id", "ID")) }
    val dateFormat = remember { SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")) }
    val imagePosts = remember(feedPosts) { feedPosts.filter { !it.imageUrl.isNullOrBlank() } }

    var showSignInDialog by remember { mutableStateOf(false) }
    var redirectedFromBiometric by remember { mutableStateOf(false) }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

    val biometricAvailable = remember(activity) {
        activity != null && BiometricAuthHelper.isAvailable(activity)
    }
    val enrolledBiometricUser = remember(userAccounts, biometricEnrolled, lastSignedInAccountKey) {
        BiometricSessionPolicy.findEnrolledAccount(lastSignedInAccountKey, userAccounts)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactScreen = maxWidth < 400.dp
        PumpaktabAppBackground(
            backgroundPath = appBackgroundPath,
            isDarkTheme = currentTheme.isDark
        )
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Sync status + Theme Switcher
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SyncStatusPill(
                        isOnline = isOnline,
                        isSyncing = isSyncing,
                        pendingCount = pendingCount,
                        onClick = onSyncClick,
                        compact = isCompactScreen
                    )
                    Surface(
                        modifier = Modifier
                            .testTag("login_theme_button")
                            .clip(RoundedCornerShape(50))
                            .clickable { showThemeSheet = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = "Ganti Tema",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = currentTheme.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Hero Header + Real-Time Clock Card
            item {
                PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlowingAnimatedLogoBadge(
                            size = if (isCompactScreen) 58.dp else 70.dp,
                            customLogoPath = appLogoPath
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PUMPAKTAB",
                                style = if (isCompactScreen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Madrasah Diniyyah Al-Rifa'ie 2",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Enkripsi AES-256 & Sinkronisasi Sheet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Live Digital Clock Panel
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Schedule,
                                        contentDescription = "Jam Real-Time",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "WAKTU REAL-TIME",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = dateFormat.format(Date(nowMillis)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = timeFormat.format(Date(nowMillis)),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Galeri Dokumentasi Carousel (Interactive Horizontal Pager)
            if (imagePosts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Galeri Dokumentasi Ujian",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        val pagerState = rememberPagerState(pageCount = { imagePosts.size })
                        HorizontalPager(
                            state = pagerState,
                            pageSpacing = 12.dp,
                            contentPadding = PaddingValues(end = 24.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { page ->
                            val post = imagePosts[page]
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9.5f),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                shadowElevation = 4.dp
                            ) {
                                Box {
                                    val galleryImageModel: Any? = post.imageUrl?.let { if (it.startsWith("/")) File(it) else it }
                                    AsyncImage(
                                        model = galleryImageModel,
                                        contentDescription = post.text,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.Black.copy(alpha = 0.82f)
                                                    )
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(14.dp)
                                    ) {
                                        Text(
                                            text = "${post.authorRole} • ${FeedTimeFormatter.formatRelativeRealtime(post.createdAt, nowMillis, post.timeLabel)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF7DD3FC)
                                        )
                                        Text(
                                            text = post.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Feed Announcements Section
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        Icons.Default.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Feed & Pembaruan Terkini",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (feedPosts.isEmpty()) {
                item {
                    PumpaktabCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    "Menunggu Pembaruan Feed",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    if (isOnline) "Ketuk tombol sinkronisasi atau masuk untuk memposting berita."
                                    else "Anda sedang offline. Feed tersimpan akan tampil otomatis setelah sinkronisasi.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(feedPosts, key = { it.id }) { post ->
                    PumpaktabCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserAvatarBadge(
                                    name = post.authorName,
                                    photoPath = userPhotosMap[post.authorName] ?: userPhotosMap[post.authorRole] ?: "",
                                    size = 34.dp
                                )
                                Column {
                                    Text(
                                        text = post.authorName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = post.authorRole,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = FeedTimeFormatter.formatRelativeRealtime(post.createdAt, nowMillis, post.timeLabel),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!post.imageUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val feedImageModel: Any = if (post.imageUrl.startsWith("/")) File(post.imageUrl) else post.imageUrl
                            AsyncImage(
                                model = feedImageModel,
                                contentDescription = post.text,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(155.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = post.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Bottom Floating Action Bar: Masuk (Sign In), Daftar (Register), Biometrik
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 700.dp)
                .fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (semantic.isGlass) 0.80f else 0.95f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            border = BorderStroke(1.dp, semantic.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        onClearAuthError()
                        redirectedFromBiometric = false
                        showSignInDialog = true
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("open_sign_in_popup"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Masuk", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                FilledTonalButton(
                    onClick = {
                        onClearAuthError()
                        redirectedFromBiometric = false
                        showRegisterDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("open_register_popup"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Daftar", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = {
                            onClearAuthError()
                            val targetUser = enrolledBiometricUser
                            if (targetUser != null && activity != null) {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    title = "Login Cepat Biometrik",
                                    subtitle = "Masuk ke akun ${targetUser.displayName} (${targetUser.role})",
                                    onSuccess = onBiometricSuccess,
                                    onError = { /* handled gracefully */ }
                                )
                            } else {
                                redirectedFromBiometric = true
                                showSignInDialog = true
                            }
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("biometric_quick_login"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            Icons.Default.Fingerprint,
                            contentDescription = if (enrolledBiometricUser != null) {
                                "Masuk cepat sebagai ${enrolledBiometricUser.displayName}"
                            } else {
                                "Masuk atau Daftar untuk Biometrik"
                            },
                            tint = if (enrolledBiometricUser != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSignInDialog) {
        SignInPopupDialog(
            userAccounts = userAccounts,
            lastSignedInAccountKey = lastSignedInAccountKey,
            enrolledBiometricUser = enrolledBiometricUser,
            redirectedFromBiometric = redirectedFromBiometric,
            authError = authError,
            isAuthBusy = isAuthBusy,
            biometricAvailable = biometricAvailable,
            appLogoPath = appLogoPath,
            onDismiss = {
                showSignInDialog = false
                redirectedFromBiometric = false
            },
            onOpenRegister = {
                showSignInDialog = false
                redirectedFromBiometric = false
                onClearAuthError()
                showRegisterDialog = true
            },
            onSubmit = onSignIn,
            onBiometricClick = {
                val targetUser = enrolledBiometricUser
                if (activity != null && targetUser != null) {
                    BiometricAuthHelper.authenticate(
                        activity = activity,
                        title = "Login Cepat Biometrik",
                        subtitle = "Masuk ke akun ${targetUser.displayName} (${targetUser.role})",
                        onSuccess = {
                            showSignInDialog = false
                            redirectedFromBiometric = false
                            onBiometricSuccess()
                        },
                        onError = {}
                    )
                }
            }
        )
    }

    if (showRegisterDialog) {
        RegisterPopupDialog(
            authError = authError,
            isAuthBusy = isAuthBusy,
            biometricAvailable = biometricAvailable,
            onDismiss = { showRegisterDialog = false },
            onSubmit = onRegister
        )
    }

    if (showThemeSheet) {
        ThemePickerSheet(
            currentPreset = currentTheme,
            onSelect = onSelectTheme,
            onDismiss = { showThemeSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignInPopupDialog(
    userAccounts: List<UserAccountEntity>,
    lastSignedInAccountKey: String,
    enrolledBiometricUser: UserAccountEntity?,
    redirectedFromBiometric: Boolean,
    authError: String?,
    isAuthBusy: Boolean,
    biometricAvailable: Boolean,
    appLogoPath: String,
    onDismiss: () -> Unit,
    onOpenRegister: () -> Unit,
    onSubmit: (String, String, Boolean?) -> Unit,
    onBiometricClick: () -> Unit
) {
    val accountOptions = remember(userAccounts) {
        val registered = userAccounts.filter { it.isRegisteredLocally }.map { it.displayName }
        (CurriculumData.ROLES + registered).distinct()
    }
    val initialAccount = remember(lastSignedInAccountKey, userAccounts, accountOptions) {
        val lastMatch = userAccounts.firstOrNull {
            it.accountKey.equals(lastSignedInAccountKey, ignoreCase = true)
        }?.displayName
        when {
            !lastMatch.isNullOrBlank() && accountOptions.contains(lastMatch) -> lastMatch
            accountOptions.contains("Penyimak") -> "Penyimak"
            else -> accountOptions.firstOrNull() ?: CurriculumData.ROLES.first()
        }
    }
    var selectedAccount by remember { mutableStateOf(initialAccount) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var enableBiometricAfterLogin by remember(selectedAccount, userAccounts) {
        val matched = userAccounts.firstOrNull {
            it.accountKey.equals(selectedAccount, ignoreCase = true) ||
                it.displayName.equals(selectedAccount, ignoreCase = true)
        }
        mutableStateOf(matched?.biometricEnabled ?: false)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Masuk Aplikasi", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlowingAnimatedLogoBadge(size = 64.dp, customLogoPath = appLogoPath)
                Spacer(modifier = Modifier.height(14.dp))

                if (redirectedFromBiometric && enrolledBiometricUser == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Biometrik Belum Terhubung ke Akun",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Silakan Masuk dengan password akun Anda atau Daftar akun baru terlebih dahulu. Setelah masuk, biometrik akan aktif sebagai login cepat khusus akun Anda.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = onOpenRegister,
                                modifier = Modifier.fillMaxWidth().height(40.dp).testTag("signin_redirect_to_register"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Daftar Akun Baru", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedAccount,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Role / Akun Pengguna") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("signin_role_dropdown"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        accountOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    selectedAccount = option
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Tampilkan Password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signin_password_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                if (biometricAvailable) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Aktifkan Biometrik untuk akun ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = enableBiometricAfterLogin,
                            onCheckedChange = { enableBiometricAfterLogin = it },
                            modifier = Modifier.testTag("signin_enable_biometric_switch")
                        )
                    }
                }

                if (!authError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = authError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { onSubmit(selectedAccount, password, enableBiometricAfterLogin) },
                    enabled = !isAuthBusy && password.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("signin_submit_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isAuthBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("KONFIRMASI MASUK", fontWeight = FontWeight.Bold)
                    }
                }

                if (biometricAvailable && enrolledBiometricUser != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onBiometricClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("signin_biometric_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Login Cepat: ${enrolledBiometricUser.displayName} (${enrolledBiometricUser.role})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegisterPopupDialog(
    authError: String?,
    isAuthBusy: Boolean,
    biometricAvailable: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Boolean) -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(CurriculumData.ROLES[1]) }
    var password by remember { mutableStateOf("") }
    var enableBiometric by remember { mutableStateOf(biometricAvailable) }
    var roleExpanded by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daftar Akun Baru", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }
                Text(
                    "Kredensial dienkripsi dengan Android Keystore AES-256 dan disinkronkan ke Google Sheet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Nama Lengkap Ustadz / Panitia") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                ExposedDropdownMenuBox(
                    expanded = roleExpanded,
                    onExpandedChange = { roleExpanded = !roleExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedRole,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Role Akses") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = roleExpanded,
                        onDismissRequest = { roleExpanded = false }
                    ) {
                        CurriculumData.ROLES.forEach { r ->
                            DropdownMenuItem(
                                text = { Text(r) },
                                onClick = {
                                    selectedRole = r
                                    roleExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password Baru (min. 4 karakter)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_password_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                if (biometricAvailable) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aktifkan Login Biometrik", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = enableBiometric,
                            onCheckedChange = { enableBiometric = it }
                        )
                    }
                }

                if (!authError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = authError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { onSubmit(displayName, selectedRole, password, enableBiometric) },
                    enabled = !isAuthBusy && displayName.isNotBlank() && password.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("register_submit_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("DAFTARKAN & MASUK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
