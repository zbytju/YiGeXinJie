package com.yigexinjie.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.FontStyleOption
import com.yigexinjie.app.data.prefs.ImageRatioOption
import com.yigexinjie.app.data.prefs.LayoutDensity
import com.yigexinjie.app.data.prefs.ThemePreset

@Immutable
data class XinJieExtras(
    val knotAccent: Color = Color(0xFFA66B60),
    val knotContainer: Color = Color(0xFFF6EBE8),
    val joyAccent: Color = Color(0xFF3E7B67),
    val joyContainer: Color = Color(0xFFE6F3EE),
    val releasedAccent: Color = Color(0xFF7B8C84),
    val releasedContainer: Color = Color(0xFFEDF1EF),
    val syncOk: Color = Color(0xFF3D7E68),
    val syncWorking: Color = Color(0xFFC48B3B),
    val syncWarn: Color = Color(0xFFB85C4E),
    val subtleDivider: Color = Color(0xFFE6E4DE),
    val cardCorner: Dp = 20.dp,
    val contentPadding: Dp = 16.dp,
    val itemSpacing: Dp = 14.dp,
    val imageRatio: Float = ImageRatioOption.CLASSIC.ratio,
    val isDark: Boolean = false
)

val LocalXinJieExtras = staticCompositionLocalOf { XinJieExtras() }

// 1. 清新素雅 — misty sage & alabaster
private val FreshLightColors = lightColorScheme(
    primary = Color(0xFF3A6B5C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEEE7),
    onPrimaryContainer = Color(0xFF15362C),
    secondary = Color(0xFF6B8178),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7EFEA),
    onSecondaryContainer = Color(0xFF23352E),
    tertiary = Color(0xFFB87660),
    background = Color(0xFFF5F8F6),
    onBackground = Color(0xFF1E2925),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E2925),
    surfaceVariant = Color(0xFFEAF0EC),
    onSurfaceVariant = Color(0xFF55635E),
    outline = Color(0xFFD0DBD5)
)

// 2. 收敛静谧 — ink & rice paper minimalism
private val RestrainedLightColors = lightColorScheme(
    primary = Color(0xFF3D4449),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6E8EA),
    onPrimaryContainer = Color(0xFF1A1E21),
    secondary = Color(0xFF6A7075),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDEEF0),
    onSecondaryContainer = Color(0xFF25282B),
    tertiary = Color(0xFF8C6E63),
    background = Color(0xFFF6F6F4),
    onBackground = Color(0xFF1E2022),
    surface = Color(0xFFFCFCFA),
    onSurface = Color(0xFF1E2022),
    surfaceVariant = Color(0xFFECECE8),
    onSurfaceVariant = Color(0xFF5C6064),
    outline = Color(0xFFD8D8D2)
)

// 3. 暖纸手账 — warm linen & sepia
private val WarmPaperLightColors = lightColorScheme(
    primary = Color(0xFF7B5E4B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF1E4D8),
    onPrimaryContainer = Color(0xFF322217),
    secondary = Color(0xFF8C7A6B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3ECE4),
    onSecondaryContainer = Color(0xFF372C23),
    tertiary = Color(0xFF5A7A68),
    background = Color(0xFFF8F3EC),
    onBackground = Color(0xFF2B231D),
    surface = Color(0xFFFFFCF8),
    onSurface = Color(0xFF2B231D),
    surfaceVariant = Color(0xFFF0E7DC),
    onSurfaceVariant = Color(0xFF6A5C50),
    outline = Color(0xFFE0D3C5)
)

// 4. 暗夜独白 — deep slate calm dark mode
private val NightDarkColors = darkColorScheme(
    primary = Color(0xFF8BBBA8),
    onPrimary = Color(0xFF102820),
    primaryContainer = Color(0xFF213C33),
    onPrimaryContainer = Color(0xFFD2EBE0),
    secondary = Color(0xFFA6B4AE),
    onSecondary = Color(0xFF1B2420),
    secondaryContainer = Color(0xFF27302C),
    onSecondaryContainer = Color(0xFFDCE5E0),
    tertiary = Color(0xFFD89A84),
    background = Color(0xFF121618),
    onBackground = Color(0xFFE6EAE8),
    surface = Color(0xFF1A2023),
    onSurface = Color(0xFFE6EAE8),
    surfaceVariant = Color(0xFF242C30),
    onSurfaceVariant = Color(0xFFA3B0AA),
    outline = Color(0xFF384348)
)

@Composable
fun XinJieTheme(
    settings: AppSettings,
    currentMindScore: Double = 0.0,
    content: @Composable () -> Unit
) {
    val effectivePreset = when (settings.themePreset) {
        ThemePreset.MOOD_ADAPTIVE -> when {
            currentMindScore <= -300 -> ThemePreset.RESTRAINED
            currentMindScore < 0 -> ThemePreset.WARM_PAPER
            else -> ThemePreset.FRESH
        }
        else -> settings.themePreset
    }

    val isDark = effectivePreset == ThemePreset.NIGHT
    val colorScheme = when (effectivePreset) {
        ThemePreset.FRESH -> FreshLightColors
        ThemePreset.RESTRAINED -> RestrainedLightColors
        ThemePreset.WARM_PAPER -> WarmPaperLightColors
        ThemePreset.NIGHT -> NightDarkColors
        ThemePreset.MOOD_ADAPTIVE -> FreshLightColors
    }

    val family = if (settings.fontStyle == FontStyleOption.SERIF) FontFamily.Serif else FontFamily.SansSerif
    val typography = Typography(
        displaySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 23.sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 15.5.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.5.sp),
        labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 11.sp)
    )

    val (pad, gap) = when (settings.layoutDensity) {
        LayoutDensity.AIRY -> 20.dp to 18.dp
        LayoutDensity.BALANCED -> 16.dp to 14.dp
        LayoutDensity.COMPACT -> 12.dp to 10.dp
    }

    val extras = if (isDark) {
        XinJieExtras(
            knotAccent = Color(0xFFD99584),
            knotContainer = Color(0xFF332320),
            joyAccent = Color(0xFF7DC4AA),
            joyContainer = Color(0xFF1D322B),
            releasedAccent = Color(0xFF9FB0A8),
            releasedContainer = Color(0xFF262D2A),
            syncOk = Color(0xFF72C2A3),
            syncWorking = Color(0xFFE0B066),
            syncWarn = Color(0xFFE08072),
            subtleDivider = Color(0xFF2B3438),
            cardCorner = settings.cardCornerDp.dp,
            contentPadding = pad,
            itemSpacing = gap,
            imageRatio = settings.imageRatio.ratio,
            isDark = true
        )
    } else {
        XinJieExtras(
            knotAccent = Color(0xFFA6665B),
            knotContainer = Color(0xFFF7EAE7),
            joyAccent = Color(0xFF387863),
            joyContainer = Color(0xFFE4F2EC),
            releasedAccent = Color(0xFF6E7D76),
            releasedContainer = Color(0xFFECEFED),
            syncOk = Color(0xFF377A62),
            syncWorking = Color(0xFFC28735),
            syncWarn = Color(0xFFB85546),
            subtleDivider = Color(0xFFE5E2DC),
            cardCorner = settings.cardCornerDp.dp,
            contentPadding = pad,
            itemSpacing = gap,
            imageRatio = settings.imageRatio.ratio,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalXinJieExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
