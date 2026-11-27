package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class PumpaktabNavTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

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

        if (semantic.isGlass) {
            val infiniteTransition = rememberInfiniteTransition(label = "glass_caustics")
            val phase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = (2f * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 9000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "caustic_phase"
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val orb1Center = Offset(
                    x = w * (0.22f + 0.08f * cos(phase)),
                    y = h * (0.18f + 0.05f * sin(phase))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38E8FF).copy(alpha = 0.24f),
                            Color(0xFF0EA5E9).copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = orb1Center,
                        radius = w * 0.55f
                    ),
                    radius = w * 0.55f,
                    center = orb1Center
                )

                val orb2Center = Offset(
                    x = w * (0.78f - 0.09f * sin(phase)),
                    y = h * (0.64f + 0.06f * cos(phase))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF81F4E1).copy(alpha = 0.20f),
                            Color(0xFF06B6D4).copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = orb2Center,
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = orb2Center
                )
            }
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
    val borderStroke = if (semantic.isGlass && accentBorderColor == null) {
        BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.48f),
                    Color(0xFF38E8FF).copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.14f)
                )
            )
        )
    } else {
        BorderStroke(1.dp, accentBorderColor ?: semantic.cardBorder)
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(
                alpha = if (semantic.isGlass) 0.68f else 0.94f
            )
        ),
        border = borderStroke,
        elevation = CardDefaults.cardElevation(defaultElevation = if (semantic.isGlass) 0.dp else 2.dp)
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
fun GlowingAnimatedLogoBadge(
    size: Dp = 84.dp,
    customLogoPath: String? = null,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val infiniteTransition = rememberInfiniteTransition(label = "glowing_logo_ring")

    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_ring_spin"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_glow_pulse"
    )

    val hasCustom = !customLogoPath.isNullOrBlank() && File(customLogoPath).exists()
    val outerSize = size + 26.dp

    Box(
        modifier = modifier.size(outerSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            val ringRadius = maxR - 5.dp.toPx()

            // Pulsing radial luminous halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = pulseAlpha * 0.55f),
                        secondaryColor.copy(alpha = pulseAlpha * 0.25f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Faint base ring track
            drawCircle(
                color = primaryColor.copy(alpha = 0.22f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Rotating glowing sweep circular line + leading bright spark
            rotate(degrees = rotationDeg, pivot = center) {
                val sweepBrush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.30f to primaryColor.copy(alpha = 0.25f),
                    0.58f to primaryColor,
                    0.78f to secondaryColor,
                    0.92f to Color.White,
                    1.00f to Color.Transparent,
                    center = center
                )
                drawCircle(
                    brush = sweepBrush,
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                val secondBrush = Brush.sweepGradient(
                    0.00f to Color.White.copy(alpha = 0.9f),
                    0.18f to tertiaryColor.copy(alpha = 0.7f),
                    0.40f to Color.Transparent,
                    1.00f to Color.Transparent,
                    center = center
                )
                drawCircle(
                    brush = secondBrush,
                    radius = ringRadius - 4.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )

                // Leading bright spark dot on the ring perimeter (~330 deg = 0.92 sweep)
                val sparkAngleRad = (0.92 * 2.0 * PI).toFloat()
                val sparkPos = Offset(
                    x = center.x + ringRadius * cos(sparkAngleRad),
                    y = center.y + ringRadius * sin(sparkAngleRad)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, primaryColor.copy(alpha = 0.65f), Color.Transparent),
                        center = sparkPos,
                        radius = 8.dp.toPx()
                    ),
                    radius = 8.dp.toPx(),
                    center = sparkPos
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.6.dp.toPx(),
                    center = sparkPos
                )
            }
        }

        Surface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(2.dp, primaryColor.copy(alpha = 0.75f)),
            shadowElevation = 8.dp
        ) {
            if (hasCustom) {
                AsyncImage(
                    model = File(customLogoPath!!),
                    contentDescription = "Logo PUMPAKTAB",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.pumpaktab_logo),
                    contentDescription = "Logo PUMPAKTAB",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }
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
    modifier: Modifier = Modifier,
    compact: Boolean = false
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
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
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
            if (!compact) {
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
            } else if (pendingCount > 0 || !isOnline || isSyncing) {
                Text(
                    text = when {
                        isSyncing -> "Sync"
                        pendingCount > 0 -> "$pendingCount"
                        else -> "Off"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun PumpaktabBottomNavBar(
    items: List<PumpaktabNavTabItem>,
    activeTabId: String,
    unreadCount: Int,
    isGlassTheme: Boolean,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val semantic = LocalPumpaktabColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val activeIdx = items.indexOfFirst { it.id == activeTabId }.coerceAtLeast(0)

    var prevIdx by remember { mutableIntStateOf(activeIdx) }
    val waveProgress = remember { Animatable(1f) }
    val flowCenterIndex by animateFloatAsState(
        targetValue = activeIdx.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessLow
        ),
        label = "liquid_nav_center"
    )
    var rippleCenterIdx by remember { mutableFloatStateOf(activeIdx.toFloat()) }

    LaunchedEffect(activeIdx) {
        if (activeIdx != prevIdx) {
            rippleCenterIdx = activeIdx.toFloat()
            prevIdx = activeIdx
            waveProgress.snapTo(0f)
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
    }

    val barContainerColor = if (isGlassTheme) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val barBorder = if (isGlassTheme) {
        BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    Color(0xFF38E8FF).copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.45f),
                    Color(0xFF81F4E1).copy(alpha = 0.55f)
                )
            )
        )
    } else {
        BorderStroke(1.dp, semantic.cardBorder)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = if (isGlassTheme) 10.dp else 0.dp, vertical = if (isGlassTheme) 6.dp else 0.dp),
        color = barContainerColor,
        shape = if (isGlassTheme) RoundedCornerShape(26.dp) else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = barBorder,
        tonalElevation = if (isGlassTheme) 0.dp else 8.dp,
        shadowElevation = if (isGlassTheme) 10.dp else 8.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            val availableWidth = this.maxWidth
            val useEqualWidth = (58.dp * items.size) <= availableWidth
            val itemWidthDp = if (useEqualWidth) availableWidth / items.size.coerceAtLeast(1) else 62.dp
            val scrollState = rememberScrollState()
            val density = LocalDensity.current

            LaunchedEffect(activeIdx, useEqualWidth, availableWidth) {
                if (!useEqualWidth) {
                    val itemPx = with(density) { itemWidthDp.toPx() }
                    val maxPx = with(density) { availableWidth.toPx() }
                    val targetScroll = (activeIdx * itemPx - (maxPx - itemPx) / 2f)
                        .toInt()
                        .coerceAtLeast(0)
                    scrollState.animateScrollTo(targetScroll)
                }
            }

            Box(
                modifier = if (useEqualWidth) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxSize()
                        .horizontalScroll(scrollState)
                }
            ) {
                val totalRowWidth = if (useEqualWidth) availableWidth else itemWidthDp * items.size

                // Liquid Glass flowing droplet & water wave canvas behind tabs
                Canvas(
                    modifier = Modifier
                        .width(totalRowWidth)
                        .height(60.dp)
                ) {
                    val slotW = size.width / items.size.coerceAtLeast(1)
                    val cx = (flowCenterIndex + 0.5f) * slotW
                    val velocityStretch = abs(activeIdx.toFloat() - flowCenterIndex)
                        .coerceIn(0f, 1.5f) * slotW * 0.28f
                    val pillW = (slotW * 0.88f + velocityStretch).coerceAtMost(size.width * 0.5f)
                    val pillH = size.height * 0.86f
                    val pillLeft = (cx - pillW / 2f).coerceIn(0f, (size.width - pillW).coerceAtLeast(0f))
                    val pillTop = (size.height - pillH) / 2f

                    // Droplet capsule gradient
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (isGlassTheme) 0.34f else 0.20f),
                                secondaryColor.copy(alpha = if (isGlassTheme) 0.42f else 0.18f),
                                primaryColor.copy(alpha = if (isGlassTheme) 0.28f else 0.16f)
                            ),
                            startX = pillLeft,
                            endX = pillLeft + pillW
                        ),
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )

                    // Flowing water surface wave inside the droplet capsule
                    val waveT = waveProgress.value
                    val waveAmplitude = (1f - waveT * 0.55f) * 4.5.dp.toPx()
                    val wavePath = Path().apply {
                        val waterMidY = pillTop + pillH * 0.55f
                        moveTo(pillLeft, pillTop + pillH)
                        lineTo(pillLeft, waterMidY)
                        val steps = 16
                        for (s in 0..steps) {
                            val frac = s.toFloat() / steps
                            val px = pillLeft + frac * pillW
                            val py = waterMidY + sin(frac * 2.4f * PI.toFloat() + waveT * 9f) * waveAmplitude
                            lineTo(px, py)
                        }
                        lineTo(pillLeft + pillW, pillTop + pillH)
                        close()
                    }
                    drawPath(
                        path = wavePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (isGlassTheme) 0.36f else 0.16f),
                                Color.Transparent
                            ),
                            startY = pillTop,
                            endY = pillTop + pillH
                        )
                    )

                    // Specular top glass rim highlight
                    if (isGlassTheme) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    primaryColor.copy(alpha = 0.40f),
                                    Color.White.copy(alpha = 0.15f)
                                )
                            ),
                            topLeft = Offset(pillLeft, pillTop),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    // Expanding water ripple effect when clicking a tab
                    if (waveT < 0.99f) {
                        val rippleCenter = Offset((rippleCenterIdx + 0.5f) * slotW, size.height / 2f)
                        val rippleRadius = (12.dp.toPx() + waveT * slotW * 0.85f)
                        val rippleAlpha = ((1f - waveT) * if (isGlassTheme) 0.72f else 0.45f).coerceIn(0f, 1f)
                        drawCircle(
                            color = primaryColor.copy(alpha = rippleAlpha),
                            radius = rippleRadius,
                            center = rippleCenter,
                            style = Stroke(width = (2.4.dp.toPx() * (1f - waveT * 0.5f)))
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .width(totalRowWidth)
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val selected = activeTabId == item.id
                        val contentColor = if (selected) {
                            primaryColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .width(itemWidthDp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectTab(item.id) }
                                .testTag("nav_tab_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                if (item.id == "feed" && unreadCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$unreadCount") } }) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = contentColor,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    ),
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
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
                        "Tersedia tema Liquid Glass Premium, Mode Gelap & Mode Terang",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            // Featured Liquid Glass Premium card
            val glass = AppThemePreset.LIQUID_GLASS
            val glassSelected = currentPreset == glass
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_preset_${glass.id}")
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        onSelect(glass)
                        onDismiss()
                    },
                shape = RoundedCornerShape(18.dp),
                color = glass.previewBackground,
                border = BorderStroke(
                    width = if (glassSelected) 2.5.dp else 1.2.dp,
                    color = if (glassSelected) glass.previewPrimary else glass.previewPrimary.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = glass.previewPrimary, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Liquid Glass Premium",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            "Efek kaca bening + gelombang air saat berpindah menu",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.previewAccent
                        )
                    }
                    if (glassSelected) {
                        Text("Aktif", style = MaterialTheme.typography.labelMedium, color = glass.previewPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Mode Gelap", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            ThemePresetRow(
                presets = AppThemePreset.entries.filter { it.isDark && it != AppThemePreset.LIQUID_GLASS },
                currentPreset = currentPreset,
                onSelect = {
                    onSelect(it)
                    onDismiss()
                }
            )

            Spacer(modifier = Modifier.height(14.dp))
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
