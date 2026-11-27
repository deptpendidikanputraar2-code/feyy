package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.R
import com.example.core.BiometricAuthHelper
import com.example.data.ActiveUserSession
import com.example.data.local.PendingSyncEntity
import com.example.data.local.UserPrefsState
import com.example.domain.CurriculumData
import com.example.ui.components.PumpaktabCard
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    session: ActiveUserSession,
    currentUserPhotoPath: String = "",
    prefs: UserPrefsState,
    currentTheme: AppThemePreset,
    isOnline: Boolean,
    isSyncing: Boolean,
    pendingSyncList: List<PendingSyncEntity>,
    menuAccess: Map<String, List<String>>,
    isKeystoreBacked: Boolean,
    onSelectTheme: (AppThemePreset) -> Unit,
    onUpdateProfileName: (String) -> Unit,
    onUpdateVisualAsset: (kind: String, uri: Uri) -> Unit,
    onResetVisualAsset: (kind: String) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onToggleMenuAccess: (String, String) -> Unit,
    onUpdateLoadingText: (String) -> Unit,
    onResetRolePassword: (String, String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val semantic = LocalPumpaktabColors.current
    val isAdmin = session.role == "Admin"

    var profileNameDraft by remember(session.displayName) { mutableStateOf(session.displayName) }
    var loadingTextDraft by remember(prefs.loadingText) { mutableStateOf(prefs.loadingText) }
    var targetRole by remember { mutableStateOf(CurriculumData.ROLES.first()) }
    var newPwd by remember { mutableStateOf("") }
    var roleExpanded by remember { mutableStateOf(false) }

    var pendingPickKind by remember { mutableStateOf("appLogo") }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateVisualAsset(pendingPickKind, uri)
        }
    }

    val biometricAvailable = remember(activity) {
        activity != null && BiometricAuthHelper.isAvailable(activity)
    }
    val syncDateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale("id", "ID")) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        // 1. Pengaturan Visual (Logo Aplikasi, Logo Blangko, Foto Profil, Background Aplikasi)
        item {
            PumpaktabCard(accentBorderColor = semantic.gold.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null, tint = semantic.gold)
                    Column {
                        Text("Kustomisasi Logo, Profil & Background", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Ubah logo menu, kop kertas ujian PDF, foto profil & gambar latar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VisualCustomizationRow(
                        title = "Logo Aplikasi",
                        subtitle = "Ubah logo header, menu & halaman login",
                        currentPath = prefs.appLogoPath,
                        fallbackIcon = Icons.Default.Image,
                        showDefaultLogoFallback = true,
                        testTag = "settings_pick_app_logo",
                        onPick = {
                            pendingPickKind = "appLogo"
                            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetVisualAsset("appLogo") }
                    )

                    VisualCustomizationRow(
                        title = "Logo Blangko / Kertas Ujian",
                        subtitle = "Ubah logo kop Blangko F4, Kartu & Surat PDF",
                        currentPath = prefs.blangkoLogoPath,
                        fallbackIcon = Icons.Default.Description,
                        showDefaultLogoFallback = true,
                        testTag = "settings_pick_blangko_logo",
                        onPick = {
                            pendingPickKind = "blangkoLogo"
                            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetVisualAsset("blangkoLogo") }
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Nama Profil User (${session.role})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = profileNameDraft,
                                    onValueChange = { profileNameDraft = it },
                                    label = { Text("Nama Tampilan") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("settings_profile_name_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = { onUpdateProfileName(profileNameDraft) },
                                    enabled = profileNameDraft.trim().length >= 2 && profileNameDraft.trim() != session.displayName,
                                    modifier = Modifier.height(48.dp).testTag("settings_save_profile_name"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Simpan")
                                }
                            }
                        }
                    }

                    VisualCustomizationRow(
                        title = "Foto Profil User",
                        subtitle = "Ubah foto avatar profil aktif (${session.displayName})",
                        currentPath = currentUserPhotoPath,
                        fallbackIcon = Icons.Default.Person,
                        showDefaultLogoFallback = false,
                        testTag = "settings_pick_profile_photo",
                        onPick = {
                            pendingPickKind = "profilePhoto"
                            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetVisualAsset("profilePhoto") }
                    )

                    VisualCustomizationRow(
                        title = "Background Aplikasi",
                        subtitle = "Ubah gambar latar belakang seluruh layar",
                        currentPath = prefs.appBackgroundPath,
                        fallbackIcon = Icons.Default.Wallpaper,
                        showDefaultLogoFallback = false,
                        testTag = "settings_pick_app_background",
                        onPick = {
                            pendingPickKind = "appBackground"
                            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetVisualAsset("appBackground") }
                    )
                }
            }
        }

        // 2. Multi-Theme Personalization (4 Dark + 4 Light)
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Tema Antarmuka (Gelap & Terang)", style = MaterialTheme.typography.titleLarge)
                        Text("Tema aktif: ${currentTheme.title}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Text("Mode Gelap", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemePreset.entries.filter { it.isDark }.forEach { preset ->
                        ThemeSwatchChip(preset = preset, selected = preset == currentTheme, onClick = { onSelectTheme(preset) })
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Mode Terang", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemePreset.entries.filter { !it.isDark }.forEach { preset ->
                        ThemeSwatchChip(preset = preset, selected = preset == currentTheme, onClick = { onSelectTheme(preset) })
                    }
                }
            }
        }

        // 3. Security & Biometric
        item {
            PumpaktabCard(accentBorderColor = semantic.success.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = semantic.success)
                    Text("Keamanan, Enkripsi & Biometrik", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    color = semantic.success.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.35f))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = semantic.success)
                        Column {
                            Text(
                                if (isKeystoreBacked) "Android Keystore AES-256-GCM Aktif" else "Enkripsi Lokal Aktif",
                                style = MaterialTheme.typography.labelLarge,
                                color = semantic.success
                            )
                            Text(
                                "Sesi login, password role, dan cache akun terenkripsi aman di perangkat.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Autentikasi Biometrik", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (biometricAvailable) {
                                    "Login cepat untuk akun ${session.displayName} (${session.role})"
                                } else {
                                    "Perangkat belum mengaktifkan biometrik"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = prefs.biometricEnabled,
                        enabled = biometricAvailable,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && activity != null) {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    title = "Konfirmasi Biometrik",
                                    subtitle = "Verifikasi untuk mengaktifkan login cepat",
                                    onSuccess = { onToggleBiometric(true) },
                                    onError = {}
                                )
                            } else {
                                onToggleBiometric(false)
                            }
                        },
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }
            }
        }

        // 4. Google Sheet & Offline Sync Status
        item {
            PumpaktabCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Database Google Sheet & Offline Sync", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Sheet ID: ${CurriculumData.GOOGLE_SHEET_ID}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Status Jaringan: ${if (isOnline) "Online (Sinkronisasi Otomatis Aktif)" else "Offline (Antrean Lokal Aktif)"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Sinkronisasi Terakhir: ${if (prefs.lastSyncMillis > 0) syncDateFmt.format(Date(prefs.lastSyncMillis)) else "Belum pernah"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Antrean Offline Tertunda: ${pendingSyncList.size} aksi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (pendingSyncList.isNotEmpty()) semantic.warning else semantic.success
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_force_sync"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (isSyncing) "Menyinkronkan..." else "Sinkronkan Sekarang dengan Google Sheet")
                }
            }
        }

        // 5. Teks Loading & Admin Controls
        item {
            PumpaktabCard {
                Text("Teks Loading Overlay", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = loadingTextDraft,
                    onValueChange = { loadingTextDraft = it },
                    label = { Text("Teks Loading Aplikasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onUpdateLoadingText(loadingTextDraft) },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Simpan Teks Loading")
                }
            }
        }

        if (isAdmin) {
            item {
                PumpaktabCard {
                    Text("Kelola Akses Menu (Role)", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(10.dp))
                    CurriculumData.ROLES.forEach { r ->
                        val activeMenus = menuAccess[r].orEmpty()
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(r, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CurriculumData.MENU_IDS.forEach { m ->
                                    val label = when (m) {
                                        "dash" -> "Dashboard"
                                        "nilai" -> "Penilaian"
                                        "data" -> "Data"
                                        "agenda" -> "Agenda & Juknis"
                                        "keuangan" -> "Keuangan"
                                        "surat" -> "Surat"
                                        "feed" -> "Berita"
                                        else -> "Pengaturan"
                                    }
                                    FilterChip(
                                        selected = activeMenus.contains(m),
                                        onClick = { onToggleMenuAccess(r, m) },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                PumpaktabCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = semantic.danger)
                        Text("Reset Password Role", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    ExposedDropdownMenuBox(expanded = roleExpanded, onExpandedChange = { roleExpanded = !roleExpanded }) {
                        OutlinedTextField(
                            value = targetRole,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pilih Role Target") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            shape = RoundedCornerShape(14.dp)
                        )
                        ExposedDropdownMenu(expanded = roleExpanded, onDismissRequest = { roleExpanded = false }) {
                            CurriculumData.ROLES.forEach { r ->
                                DropdownMenuItem(text = { Text(r) }, onClick = { targetRole = r; roleExpanded = false })
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        label = { Text("Password Baru") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (newPwd.isNotBlank()) {
                                onResetRolePassword(targetRole, newPwd)
                                newPwd = ""
                            }
                        },
                        enabled = newPwd.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.danger),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Perbarui Password Role")
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun VisualCustomizationRow(
    title: String,
    subtitle: String,
    currentPath: String,
    fallbackIcon: ImageVector,
    showDefaultLogoFallback: Boolean,
    testTag: String,
    onPick: () -> Unit,
    onReset: () -> Unit
) {
    val hasCustom = currentPath.isNotBlank() && (currentPath.startsWith("http") || File(currentPath).exists())
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                if (hasCustom) {
                    val model: Any = if (currentPath.startsWith("http")) currentPath else File(currentPath)
                    AsyncImage(
                        model = model,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (showDefaultLogoFallback) {
                    Image(
                        painter = painterResource(id = R.drawable.pumpaktab_logo),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.padding(6.dp)
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(fallbackIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasCustom) {
                    IconButton(onClick = onReset) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset $title", tint = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedButton(
                    onClick = onPick,
                    modifier = Modifier.height(40.dp).testTag(testTag),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ubah", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchChip(
    preset: AppThemePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("settings_theme_${preset.id}"),
        shape = RoundedCornerShape(14.dp),
        color = preset.previewBackground,
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) preset.previewPrimary else Color.Gray.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(preset.previewPrimary))
            Text(
                text = preset.title,
                style = MaterialTheme.typography.labelMedium,
                color = if (preset.isDark) Color.White else Color(0xFF0F172A),
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
            )
        }
    }
}
