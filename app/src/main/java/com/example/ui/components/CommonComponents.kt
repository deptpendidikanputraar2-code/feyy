package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File

@Composable
fun PumpaktabAppBackground(
    backgroundPath: String?,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPumpaktabColors.current
    val hasCustomBg = !backgroundPath.isNullOrBlank() && File(backgroundPath).exists()

    Box(modifier = modifier.fillMaxSize()) {
        if (hasCustomBg) {
            AsyncImage(
                model = File(backgroundPath!!),
                contentDescription = "Latar Belakang Aplikasi",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Adaptive readability overlay matching dark/light mode
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (isDarkTheme) {
                                listOf(
                                    Color(0xFF070C1B).copy(alpha = 0.72f),
                                    Color(0xFF0F172A).copy(alpha = 0.84f)
                                )
                            } else {
                                listOf(
                                    Color(0xFFF8FAFC).copy(alpha = 0.62f),
                                    Color(0xFFE2E8F0).copy(alpha = 0.80f)
                                )
                            }
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background,
                                semantic.gradientEnd,
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun PumpaktabCard(
    modifier: Modifier = Modifier,
    accentBorderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val semantic = LocalPumpaktabColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        ),
        border = BorderStroke(1.dp, accentBorderColor ?: semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun PumpaktabLogoBadge(
    size: Dp = 56.dp,
    customLogoPath: String? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPumpaktabColors.current
    val hasCustom = !customLogoPath.isNullOrBlank() && File(customLogoPath).exists()
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(2.dp, semantic.gold.copy(alpha = 0.8f)),
        shadowElevation = 6.dp
    ) {
        if (hasCustom) {
            AsyncImage(
                model = File(customLogoPath!!),
                contentDescription = "Logo PUMPAKTAB",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(3.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.pumpaktab_logo),
                contentDescription = "Logo PUMPAKTAB",
                contentScale = ContentScale.Fit,
                modifier = Modifier.padding(4.dp)
            )
        }
    }
}

@Composable
fun UserAvatarBadge(
    name: String,
    photoPath: String?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val hasPhoto = !photoPath.isNullOrBlank() && (photoPath.startsWith("http") || File(photoPath).exists())
    if (hasPhoto) {
        val model: Any = if (photoPath!!.startsWith("http")) photoPath else File(photoPath)
        AsyncImage(
            model = model,
            contentDescription = "Foto Profil $name",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.firstOrNull()?.uppercase() ?: "U",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SyncStatusPill(
    isOnline: Boolean,
    isSyncing: Boolean,
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPumpaktabColors.current
    val pillColor by animateColorAsState(
        targetValue = when {
            isSyncing -> MaterialTheme.colorScheme.primaryContainer
            !isOnline -> semantic.warning.copy(alpha = 0.16f)
            pendingCount > 0 -> semantic.info.copy(alpha = 0.18f)
            else -> semantic.success.copy(alpha = 0.16f)
        },
        label = "sync_pill_color"
    )
    val contentColor = when {
        isSyncing -> MaterialTheme.colorScheme.primary
        !isOnline -> semantic.warning
        pendingCount > 0 -> semantic.info
        else -> semantic.success
    }

    Surface(
        modifier = modifier
            .testTag("sync_status_pill")
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = pillColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = when {
                        !isOnline -> Icons.Default.CloudOff
                        pendingCount > 0 -> Icons.Default.Sync
                        else -> Icons.Default.CloudDone
                    },
                    contentDescription = "Status Sinkronisasi",
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = when {
                    isSyncing -> "Menyinkronkan..."
                    !isOnline && pendingCount > 0 -> "Offline • $pendingCount Antre"
                    !isOnline -> "Mode Offline"
                    pendingCount > 0 -> "Kirim $pendingCount Antrean"
                    else -> "Sheet Terhubung"
                },
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    currentPreset: AppThemePreset,
    onSelect: (AppThemePreset) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Pilih Tema Tampilan", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Tersedia pilihan Mode Gelap & Mode Terang yang nyaman di mata",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Text("Mode Gelap", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            ThemePresetRow(
                presets = AppThemePreset.entries.filter { it.isDark },
                currentPreset = currentPreset,
                onSelect = {
                    onSelect(it)
                    onDismiss()
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text("Mode Terang", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            ThemePresetRow(
                presets = AppThemePreset.entries.filter { !it.isDark },
                currentPreset = currentPreset,
                onSelect = {
                    onSelect(it)
                    onDismiss()
                }
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThemePresetRow(
    presets: List<AppThemePreset>,
    currentPreset: AppThemePreset,
    onSelect: (AppThemePreset) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(presets) { preset ->
            val selected = preset == currentPreset
            Surface(
                modifier = Modifier
                    .width(148.dp)
                    .testTag("theme_preset_${preset.id}")
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(preset) },
                shape = RoundedCornerShape(16.dp),
                color = preset.previewBackground,
                border = BorderStroke(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) preset.previewPrimary else Color.Gray.copy(alpha = 0.35f)
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(preset.previewPrimary)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(preset.previewAccent)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = preset.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (preset.isDark) Color.White else Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (selected) "Aktif" else preset.subtitle.substringAfter("• "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) preset.previewPrimary else Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
