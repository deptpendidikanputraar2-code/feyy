package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

enum class AppThemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewPrimary: Color,
    val previewBackground: Color,
    val previewAccent: Color
) {
    MIDNIGHT_NEON(
        id = "midnight_neon",
        title = "Midnight Neon",
        subtitle = "Gelap • Biru Langit & Indigo",
        isDark = true,
        previewPrimary = Color(0xFF38BDF8),
        previewBackground = Color(0xFF090F1E),
        previewAccent = Color(0xFF818CF8)
    ),
    MADINAH_EMERALD_DARK(
        id = "madinah_emerald_dark",
        title = "Madinah Emerald",
        subtitle = "Gelap • Zamrud & Emas",
        isDark = true,
        previewPrimary = Color(0xFF10B981),
        previewBackground = Color(0xFF061612),
        previewAccent = Color(0xFFFBBF24)
    ),
    OBSIDIAN_GOLD(
        id = "obsidian_gold",
        title = "Obsidian Royal Gold",
        subtitle = "Gelap • Hitam Elegan & Amber",
        isDark = true,
        previewPrimary = Color(0xFFF59E0B),
        previewBackground = Color(0xFF111115),
        previewAccent = Color(0xFF38BDF8)
    ),
    CRIMSON_VELVET(
        id = "crimson_velvet",
        title = "Velvet Plum",
        subtitle = "Gelap • Ungu Tua & Rose",
        isDark = true,
        previewPrimary = Color(0xFFC084FC),
        previewBackground = Color(0xFF140D1F),
        previewAccent = Color(0xFFFB7185)
    ),
    AURORA_SKY_LIGHT(
        id = "aurora_sky_light",
        title = "Aurora Sky",
        subtitle = "Terang • Biru Cerah & Bersih",
        isDark = false,
        previewPrimary = Color(0xFF0284C7),
        previewBackground = Color(0xFFF3F8FF),
        previewAccent = Color(0xFF4F46E5)
    ),
    IVORY_SAGE_LIGHT(
        id = "ivory_sage_light",
        title = "Ivory Madinah",
        subtitle = "Terang • Hijau Zamrud & Gading",
        isDark = false,
        previewPrimary = Color(0xFF0B6E4F),
        previewBackground = Color(0xFFF6FAF7),
        previewAccent = Color(0xFFD97706)
    ),
    WARM_PARCHMENT_LIGHT(
        id = "warm_parchment_light",
        title = "Parchment Kitab",
        subtitle = "Terang • Krem Hangat Ramah Mata",
        isDark = false,
        previewPrimary = Color(0xFFB45309),
        previewBackground = Color(0xFFFDF8EE),
        previewAccent = Color(0xFF0F766E)
    ),
    LAVENDER_MIST_LIGHT(
        id = "lavender_mist_light",
        title = "Lavender Mist",
        subtitle = "Terang • Violet Lembut & Modern",
        isDark = false,
        previewPrimary = Color(0xFF7C3AED),
        previewBackground = Color(0xFFF8F5FF),
        previewAccent = Color(0xFF0EA5E9)
    ),
    LIQUID_GLASS(
        id = "liquid_glass",
        title = "Liquid Glass",
        subtitle = "Premium • Kaca Cair & Efek Air",
        isDark = true,
        previewPrimary = Color(0xFF38E8FF),
        previewBackground = Color(0xFF061523),
        previewAccent = Color(0xFF81F4E1)
    );

    companion object {
        fun fromId(id: String): AppThemePreset = entries.firstOrNull { it.id == id } ?: MIDNIGHT_NEON
    }
}

data class PumpaktabSemanticColors(
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val gold: Color,
    val cardBorder: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val isGlass: Boolean = false
)

fun AppThemePreset.toColorScheme(): ColorScheme = when (this) {
    AppThemePreset.MIDNIGHT_NEON -> darkColorScheme(
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF041C2C),
        primaryContainer = Color(0xFF0F2942),
        onPrimaryContainer = Color(0xFFBAE6FD),
        secondary = Color(0xFF818CF8),
        onSecondary = Color(0xFF0E1238),
        secondaryContainer = Color(0xFF1E2252),
        onSecondaryContainer = Color(0xFFE0E7FF),
        tertiary = Color(0xFFFBBF24),
        onTertiary = Color(0xFF2B1B00),
        background = Color(0xFF090F1E),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF111A2E),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1B2742),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0xFF2D3E5E),
        error = Color(0xFFFB7185),
        onError = Color(0xFF3B0613)
    )

    AppThemePreset.MADINAH_EMERALD_DARK -> darkColorScheme(
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF022C22),
        primaryContainer = Color(0xFF0A382B),
        onPrimaryContainer = Color(0xFFA7F3D0),
        secondary = Color(0xFFFBBF24),
        onSecondary = Color(0xFF2D1C00),
        secondaryContainer = Color(0xFF3B2B08),
        onSecondaryContainer = Color(0xFFFDE68A),
        tertiary = Color(0xFF34D399),
        onTertiary = Color(0xFF022C22),
        background = Color(0xFF061612),
        onBackground = Color(0xFFECFDF5),
        surface = Color(0xFF0D231D),
        onSurface = Color(0xFFECFDF5),
        surfaceVariant = Color(0xFF15342B),
        onSurfaceVariant = Color(0xFF9CAFA7),
        outline = Color(0xFF254D41),
        error = Color(0xFFFB7185),
        onError = Color(0xFF3B0613)
    )

    AppThemePreset.OBSIDIAN_GOLD -> darkColorScheme(
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF281700),
        primaryContainer = Color(0xFF3A280A),
        onPrimaryContainer = Color(0xFFFDE68A),
        secondary = Color(0xFF38BDF8),
        onSecondary = Color(0xFF062336),
        secondaryContainer = Color(0xFF132D42),
        onSecondaryContainer = Color(0xFFBAE6FD),
        tertiary = Color(0xFF34D399),
        background = Color(0xFF101014),
        onBackground = Color(0xFFFAFAFA),
        surface = Color(0xFF191920),
        onSurface = Color(0xFFFAFAFA),
        surfaceVariant = Color(0xFF24242F),
        onSurfaceVariant = Color(0xFFA1A1AA),
        outline = Color(0xFF383846),
        error = Color(0xFFF87171),
        onError = Color(0xFF3B0613)
    )

    AppThemePreset.CRIMSON_VELVET -> darkColorScheme(
        primary = Color(0xFFC084FC),
        onPrimary = Color(0xFF2A0A4A),
        primaryContainer = Color(0xFF381959),
        onPrimaryContainer = Color(0xFFF3E8FF),
        secondary = Color(0xFFFB7185),
        onSecondary = Color(0xFF3F0714),
        secondaryContainer = Color(0xFF4A1324),
        onSecondaryContainer = Color(0xFFFFE4E6),
        tertiary = Color(0xFF38BDF8),
        background = Color(0xFF130B1D),
        onBackground = Color(0xFFF5F3FF),
        surface = Color(0xFF1E132D),
        onSurface = Color(0xFFF5F3FF),
        surfaceVariant = Color(0xFF2B1D3F),
        onSurfaceVariant = Color(0xFFBBAFD1),
        outline = Color(0xFF43305E),
        error = Color(0xFFFB7185),
        onError = Color(0xFF3B0613)
    )

    AppThemePreset.AURORA_SKY_LIGHT -> lightColorScheme(
        primary = Color(0xFF0284C7),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0F2FE),
        onPrimaryContainer = Color(0xFF0C4A6E),
        secondary = Color(0xFF4F46E5),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0E7FF),
        onSecondaryContainer = Color(0xFF312E81),
        tertiary = Color(0xFFD97706),
        onTertiary = Color.White,
        background = Color(0xFFF3F8FF),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE8F0FC),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFCBD5E1),
        error = Color(0xFFE11D48),
        onError = Color.White
    )

    AppThemePreset.IVORY_SAGE_LIGHT -> lightColorScheme(
        primary = Color(0xFF0B6E4F),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD1FAE5),
        onPrimaryContainer = Color(0xFF064E3B),
        secondary = Color(0xFFD97706),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFEF3C7),
        onSecondaryContainer = Color(0xFF78350F),
        tertiary = Color(0xFF0284C7),
        background = Color(0xFFF5FAF7),
        onBackground = Color(0xFF0F241D),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F241D),
        surfaceVariant = Color(0xFFE5F2EB),
        onSurfaceVariant = Color(0xFF3F594F),
        outline = Color(0xFFC2DDD0),
        error = Color(0xFFDC2626),
        onError = Color.White
    )

    AppThemePreset.WARM_PARCHMENT_LIGHT -> lightColorScheme(
        primary = Color(0xFFB45309),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFEF3C7),
        onPrimaryContainer = Color(0xFF78350F),
        secondary = Color(0xFF0F766E),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCFBF1),
        onSecondaryContainer = Color(0xFF134E4A),
        tertiary = Color(0xFF2563EB),
        background = Color(0xFFFDF8EE),
        onBackground = Color(0xFF292118),
        surface = Color(0xFFFFFCF5),
        onSurface = Color(0xFF292118),
        surfaceVariant = Color(0xFFF4EAD8),
        onSurfaceVariant = Color(0xFF665846),
        outline = Color(0xFFE2D3BA),
        error = Color(0xFFDC2626),
        onError = Color.White
    )

    AppThemePreset.LAVENDER_MIST_LIGHT -> lightColorScheme(
        primary = Color(0xFF7C3AED),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFEDE9FE),
        onPrimaryContainer = Color(0xFF4C1D95),
        secondary = Color(0xFF0EA5E9),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0F2FE),
        onSecondaryContainer = Color(0xFF0C4A6E),
        tertiary = Color(0xFF10B981),
        background = Color(0xFFF8F5FF),
        onBackground = Color(0xFF1E1633),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1E1633),
        surfaceVariant = Color(0xFFEEE8FB),
        onSurfaceVariant = Color(0xFF5A4E75),
        outline = Color(0xFFD9CCF2),
        error = Color(0xFFE11D48),
        onError = Color.White
    )

    AppThemePreset.LIQUID_GLASS -> darkColorScheme(
        primary = Color(0xFF38E8FF),
        onPrimary = Color(0xFF022330),
        primaryContainer = Color(0xFF0E3952),
        onPrimaryContainer = Color(0xFFC8F7FF),
        secondary = Color(0xFF81F4E1),
        onSecondary = Color(0xFF022B26),
        secondaryContainer = Color(0xFF103F48),
        onSecondaryContainer = Color(0xFFD6FFF8),
        tertiary = Color(0xFFFDE047),
        onTertiary = Color(0xFF2B2200),
        background = Color(0xFF051320),
        onBackground = Color(0xFFEFF9FF),
        surface = Color(0xFF0C2438),
        onSurface = Color(0xFFF0FAFF),
        surfaceVariant = Color(0xFF13344D),
        onSurfaceVariant = Color(0xFF9ED0E8),
        outline = Color(0xFF38BDF8),
        error = Color(0xFFFB7185),
        onError = Color(0xFF3B0613)
    )
}

fun AppThemePreset.toSemanticColors(): PumpaktabSemanticColors {
    return when {
        this == AppThemePreset.LIQUID_GLASS -> PumpaktabSemanticColors(
            success = Color(0xFF34EAB9),
            warning = Color(0xFFFDE047),
            danger = Color(0xFFFB7185),
            info = Color(0xFF38E8FF),
            gold = Color(0xFF7DD3FC),
            cardBorder = Color(0x667DE8FF),
            gradientStart = Color(0xFF04111D),
            gradientEnd = Color(0xFF0D3A58),
            isGlass = true
        )
        isDark -> PumpaktabSemanticColors(
            success = Color(0xFF34D399),
            warning = Color(0xFFFBBF24),
            danger = Color(0xFFFB7185),
            info = Color(0xFF38BDF8),
            gold = Color(0xFFF59E0B),
            cardBorder = Color(0x28FFFFFF),
            gradientStart = previewBackground,
            gradientEnd = previewPrimary.copy(alpha = 0.22f)
        )
        else -> PumpaktabSemanticColors(
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFE11D48),
            info = Color(0xFF0284C7),
            gold = Color(0xFFB45309),
            cardBorder = Color(0x1F0F172A),
            gradientStart = previewBackground,
            gradientEnd = previewPrimary.copy(alpha = 0.08f)
        )
    }
}
